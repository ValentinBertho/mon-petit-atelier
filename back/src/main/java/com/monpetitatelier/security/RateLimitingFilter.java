package com.monpetitatelier.security;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;


@Component
@Order(1)
@Slf4j
public class RateLimitingFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000L;
    /** Un bucket sans requête depuis 10 min est supprimé. */
    private static final long STALE_BUCKET_MS = 600_000L;
    private static final long EVICTION_INTERVAL_MS = 60_000L;

    private final java.util.concurrent.atomic.AtomicLong lastEviction =
            new java.util.concurrent.atomic.AtomicLong(Instant.now().toEpochMilli());

    // key = "IP::path-bucket"  → timestamps of requests in the current window
    private final Map<String, Deque<Long>> windowMap = new ConcurrentHashMap<>();

    /**
     * Interrupteur réservé au test de charge. Les quotas sont comptés par IP : sous k6, les
     * centaines de VU partagent l'adresse du runner et se heurtent aux 5 connexions/min bien
     * avant de solliciter le code mesuré. Le benchmark nocturne mesurait ainsi le filtre et
     * non l'application — 2 063 réponses 429 sur 2 324 requêtes au dernier relevé.
     *
     * <p>Vaut {@code true} partout ailleurs, y compris en développement : c'est la protection
     * contre le bourrage d'identifiants.
     */
    @Value("${app.rate-limit.enabled:true}")
    private boolean enabled;

    @PostConstruct
    void avertirSiDesactive() {
        if (!enabled) {
            log.warn("[RATE-LIMIT] Limitation de débit DÉSACTIVÉE (app.rate-limit.enabled=false) — "
                    + "réservé au test de charge. Aucune protection contre le bourrage d'identifiants.");
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        String path = request.getRequestURI().replaceFirst("/api", "");
        int limit = enabled ? resolveLimit(path) : 0;

        if (limit > 0) {
            String ip = resolveIp(request);
            String bucket = ip + "::" + resolveBucket(path);

            if (!isAllowed(bucket, limit)) {
                log.warn("Rate limit exceeded: ip={} path={}", ip, path);
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setHeader("Retry-After", "60");
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"Trop de tentatives, veuillez réessayer dans 60 secondes.\"}");
                return;
            }
        }

        chain.doFilter(request, response);
    }

    /** Purge des buckets inactifs : sans elle, la map grossit indéfiniment avec les IP vues. */
    private void evictStaleBuckets(long now) {
        windowMap.entrySet().removeIf(entry -> {
            Deque<Long> stamps = entry.getValue();
            synchronized (stamps) {
                return stamps.isEmpty() || now - stamps.peekLast() > STALE_BUCKET_MS;
            }
        });
    }

    private boolean isAllowed(String bucket, int limit) {
        long now = Instant.now().toEpochMilli();

        if (now - lastEviction.get() > EVICTION_INTERVAL_MS
                && lastEviction.compareAndSet(lastEviction.get(), now)) {
            evictStaleBuckets(now);
        }

        Deque<Long> timestamps = windowMap.computeIfAbsent(bucket, k -> new ArrayDeque<>());

        synchronized (timestamps) {
            // evict entries outside the window
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= limit) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }

    private int resolveLimit(String path) {
        if (path.equals("/auth/login") || path.equals("/auth/mfa/verify") || path.equals("/auth/forgot-password")
                || path.equals("/public/client-access")) return 5;
        if (path.startsWith("/auth/")) return 20;
        if (path.contains("/hold") || path.contains("/confirm") || path.contains("/resend-otp")) return 10;
        // Webhooks signés (Resend) : la signature fait foi, et un lot de réponses ne doit pas être refusé.
        if (path.startsWith("/public/webhooks/")) return 0;
        if (path.startsWith("/public/")) return 30;
        // Une inspection compte une quinzaine de points : une photo par point ne doit pas être refusée.
        if (path.equals("/upload") || path.startsWith("/upload/")) return 30;
        return 0; // no limit on other paths
    }

    private String resolveBucket(String path) {
        if (path.equals("/auth/login") || path.equals("/auth/mfa/verify") || path.equals("/auth/forgot-password")
                || path.equals("/public/client-access")) return "auth-sensitive";
        if (path.startsWith("/auth/")) return "auth";
        if (path.contains("/hold") || path.contains("/confirm") || path.contains("/resend-otp")) return "public-booking";
        if (path.equals("/upload") || path.startsWith("/upload/")) return "upload";
        return "public";
    }

    public static String resolveIp(HttpServletRequest request) {
        // X-Forwarded-For is appended left-to-right: [client, proxy1, ...]. A client can forge the
        // left-most entries, so we take the RIGHT-MOST one (added by our trusted edge/proxy) to
        // prevent rate-limit bypass via a spoofed header. Falls back to the socket address.
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] parts = forwarded.split(",");
            String last = parts[parts.length - 1].trim();
            if (!last.isEmpty()) {
                return last;
            }
        }
        return request.getRemoteAddr();
    }
}
