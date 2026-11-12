package com.monpetitatelier.security;

import com.monpetitatelier.util.DemoSandbox;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    /** Attribut de requête portant l'e-mail de l'admin quand la session est usurpée. */
    public static final String IMPERSONATOR_ATTRIBUTE = "_impersonator_email";

    private static final List<String> PUBLIC_PATHS = List.of(
            "/auth/**",
            "/public/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html"
    );

    /**
     * Routes sous un motif public qui ont malgré tout besoin d'un utilisateur authentifié.
     *
     * <p>{@code /auth/sse-token} délivre le jeton éphémère que l'EventSource du front présente
     * ensuite en query param : il ne peut être émis qu'au nom de l'appelant. Laissé sous
     * {@code /auth/**}, le filtre était sauté et le contrôleur recevait un principal nul.
     *
     * <p>Les quatre suivantes souffraient du même défaut : elles déclarent un
     * {@code @AuthenticationPrincipal UserDetails} que le filtre, sauté, ne renseignait jamais —
     * NPE puis HTTP 500 à chaque appel, jamais 401. Le front ne les appelle pas (il passe par
     * {@code /client-portal/profile}), d'où leur passage inaperçu jusqu'à ce que la chauffe du
     * benchmark nocturne appelle {@code /auth/me}.
     */
    private static final List<String> AUTHENTICATED_PATHS = List.of(
            "/auth/sse-token",
            "/auth/me",
            "/auth/client-profile",
            "/auth/change-password",
            "/auth/profile"
    );

    private final JwtTokenProvider jwtTokenProvider;
    private final UserDetailsService userDetailsService;
    private final com.monpetitatelier.service.TokenBlacklistService tokenBlacklistService;
    private final com.monpetitatelier.service.SseTokenService sseTokenService;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        try {
            String jwt = extractTokenFromRequest(request);

            if ("__SSE_TOKEN__".equals(jwt)) {
                String email = (String) request.getAttribute("_sse_email");
                if (email != null) {
                    UserDetails userDetails = userDetailsService.loadUserByUsername(email);
                    if (!userDetails.isEnabled()) {
                        filterChain.doFilter(request, response);
                        return;
                    }
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
                filterChain.doFilter(request, response);
                return;
            }

            // A refresh token must never authenticate an API request (only /auth/refresh accepts it).
            if (StringUtils.hasText(jwt) && jwtTokenProvider.isAccessToken(jwt) && !tokenBlacklistService.isBlacklisted(jwt)) {
                String email = jwtTokenProvider.getUsernameFromToken(jwt);

                UserDetails userDetails = userDetailsService.loadUserByUsername(email);

                // Compte désactivé (ex-salarié, compte suspendu) ou jeton antérieur au dernier
                // changement de mot de passe : la requête reste anonyme, la route répond 401.
                if (!isStillValidFor(userDetails, jwt)) {
                    filterChain.doFilter(request, response);
                    return;
                }

                // Session « voir en tant que » : le jeton porte l'admin réel dans le claim "act".
                // On authentifie bien l'utilisateur cible (avec SES droits), mais on marque le
                // principal pour que le garde-fou et le journal d'audit sachent qui agit vraiment.
                String actor = jwtTokenProvider.getActorFromToken(jwt);
                if (actor != null && userDetails instanceof UserPrincipal principal) {
                    userDetails = principal.impersonatedBy(actor);
                    request.setAttribute(IMPERSONATOR_ATTRIBUTE, actor);
                }

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                authentication.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request)
                );

                SecurityContextHolder.getContext().setAuthentication(authentication);
                DemoSandbox.setActive(DemoSandbox.isSandboxEmail(email));
            }
        } catch (Exception ex) {
            log.error("Could not set user authentication in security context: {}", ex.getMessage());
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            DemoSandbox.setActive(false);
        }
    }

    private boolean isStillValidFor(UserDetails userDetails, String jwt) {
        if (!userDetails.isEnabled()) return false;
        if (userDetails instanceof UserPrincipal principal) {
            return principal.acceptsTokenIssuedAt(jwtTokenProvider.getIssuedAtFromToken(jwt));
        }
        return true;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getServletPath();
        if (AUTHENTICATED_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path))) {
            return false;
        }
        return PUBLIC_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private String extractTokenFromRequest(HttpServletRequest request) {
        // 1. Authorization header (primary for API clients and existing mobile/desktop clients)
        String bearerToken = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }

        // 2. httpOnly cookie (preferred for browser SPA — protects against XSS)
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("jwt".equals(cookie.getName()) && StringUtils.hasText(cookie.getValue())) {
                    return cookie.getValue();
                }
            }
        }

        // 3. One-time SSE token (replaces raw JWT query param for EventSource connections)
        String sseToken = request.getParameter("sseToken");
        if (StringUtils.hasText(sseToken)) {
            String email = sseTokenService.consumeToken(sseToken);
            if (email != null) {
                request.setAttribute("_sse_email", email);
                return "__SSE_TOKEN__";
            }
        }
        return null;
    }
}
