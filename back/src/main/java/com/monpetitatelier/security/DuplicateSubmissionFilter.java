package com.monpetitatelier.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Un envoi reçu deux fois ne crée qu'une fois.
 *
 * <p>Double appui sur « Enregistrer », réseau du comptoir qui relance la requête, deux onglets :
 * le même envoi arrivait deux fois et créait deux clients, deux véhicules et deux OR (vu à
 * l'audit du 26/12). Pour les créations et règlements d'un atelier ({@code POST} et
 * {@code PATCH} sous {@code /garages/}), l'envoi est reconnu à son empreinte : compte connecté,
 * méthode, adresse et contenu. Le même envoi reçu dans les {@value #WINDOW_SECONDS} secondes
 * reçoit la réponse du premier, sans rien refaire. S'il arrive pendant que le premier est en
 * cours, il attend sa réponse.
 *
 * <p>Seules les réponses réussies sont gardées : un premier envoi refusé peut être corrigé et
 * renvoyé. Rien de lisible n'est stocké en dehors de la réponse, purgée au bout d'un jour.
 * Après le filtre de Spring Security, donc seulement pour un compte connecté.
 */
@Component
@Order(2)
@RequiredArgsConstructor
@Slf4j
public class DuplicateSubmissionFilter extends OncePerRequestFilter {

    static final int WINDOW_SECONDS = 30;
    private static final long WAIT_MS = 15_000L;
    private static final long POLL_MS = 100L;
    private static final int MAX_STORED_BODY = 512 * 1024;
    private static final long PURGE_INTERVAL_MS = 600_000L;

    private final JdbcTemplate jdbcTemplate;
    private final AtomicLong lastPurge = new AtomicLong();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        if (!"POST".equals(method) && !"PATCH".equals(method)) {
            return true;
        }
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase().startsWith("multipart/")) {
            return true;
        }
        return !request.getRequestURI().replaceFirst("^/api", "").startsWith("/garages/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String account = currentAccount();
        if (account == null) {
            chain.doFilter(request, response);
            return;
        }
        purgeOldRowsNowAndThen();

        CachedBodyRequest cached = new CachedBodyRequest(request);
        String hash = fingerprint(account, request, cached.body);

        if (!reserve(hash)) {
            Map<String, Object> earlier = waitForEarlier(hash);
            if (earlier != null) {
                replay(earlier, response);
                return;
            }
            // Le premier envoi a échoué ou n'a pas répondu à temps : celui-ci est traité.
            if (!reserve(hash)) {
                chain.doFilter(cached, response);
                return;
            }
        }

        ContentCachingResponseWrapper captured = new ContentCachingResponseWrapper(response);
        boolean stored = false;
        try {
            chain.doFilter(cached, captured);
            stored = store(hash, captured);
        } finally {
            if (!stored) {
                jdbcTemplate.update("DELETE FROM request_replays WHERE request_hash = ?", hash);
            }
            captured.copyBodyToResponse();
        }
    }

    private String currentAccount() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return auth.getName();
    }

    private boolean reserve(String hash) {
        Timestamp windowStart = Timestamp.valueOf(LocalDateTime.now().minusSeconds(WINDOW_SECONDS));
        jdbcTemplate.update("DELETE FROM request_replays WHERE request_hash = ? AND created_at < ?",
                hash, windowStart);
        try {
            jdbcTemplate.update("INSERT INTO request_replays (request_hash, created_at) VALUES (?, ?)",
                    hash, Timestamp.valueOf(LocalDateTime.now()));
            return true;
        } catch (DuplicateKeyException alreadyThere) {
            return false;
        }
    }

    private Map<String, Object> waitForEarlier(String hash) {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (System.currentTimeMillis() < deadline) {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "SELECT status_code, response_body FROM request_replays WHERE request_hash = ?", hash);
            if (rows.isEmpty()) {
                return null;
            }
            if (rows.get(0).get("status_code") != null) {
                return rows.get(0);
            }
            try {
                Thread.sleep(POLL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    private boolean store(String hash, ContentCachingResponseWrapper captured) {
        int status = captured.getStatus();
        byte[] body = captured.getContentAsByteArray();
        String contentType = captured.getContentType();
        boolean json = body.length == 0 || (contentType != null && contentType.contains("json"));
        if (status < 200 || status >= 300 || !json || body.length > MAX_STORED_BODY) {
            return false;
        }
        jdbcTemplate.update("UPDATE request_replays SET status_code = ?, response_body = ?, updated_at = ? "
                        + "WHERE request_hash = ?",
                status, new String(body, StandardCharsets.UTF_8), Timestamp.valueOf(LocalDateTime.now()), hash);
        return true;
    }

    private void replay(Map<String, Object> earlier, HttpServletResponse response) throws IOException {
        log.info("[DOUBLON] Envoi identique reçu deux fois, réponse du premier renvoyée");
        response.setStatus(((Number) earlier.get("status_code")).intValue());
        response.setHeader("X-Duplicate-Submission", "true");
        String body = (String) earlier.get("response_body");
        if (body != null && !body.isEmpty()) {
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(body);
        }
    }

    private void purgeOldRowsNowAndThen() {
        long now = System.currentTimeMillis();
        long last = lastPurge.get();
        if (now - last > PURGE_INTERVAL_MS && lastPurge.compareAndSet(last, now)) {
            jdbcTemplate.update("DELETE FROM request_replays WHERE created_at < ?",
                    Timestamp.valueOf(LocalDateTime.now().minusDays(1)));
        }
    }

    static String fingerprint(String account, HttpServletRequest request, byte[] body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(account.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(request.getMethod().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(request.getRequestURI().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            if (request.getQueryString() != null) {
                digest.update(request.getQueryString().getBytes(StandardCharsets.UTF_8));
            }
            digest.update((byte) 0);
            digest.update(body);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Corps lu une fois pour l'empreinte, puis relu par le contrôleur. */
    static final class CachedBodyRequest extends HttpServletRequestWrapper {
        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request) throws IOException {
            super(request);
            this.body = request.getInputStream().readAllBytes();
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return in.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public int read() {
                    return in.read();
                }

                @Override
                public int read(byte[] b, int off, int len) {
                    return in.read(b, off, len);
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
