package com.monpetitatelier.util;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

/**
 * Cookies de session : HttpOnly (illisibles par un script de la page), Secure, SameSite=Strict.
 * Le navigateur est seul à détenir le jeton ; le front ne le stocke pas.
 */
public final class AuthCookies {

    private AuthCookies() {
    }

    /** Pose le jeton d'accès (1 h) et le jeton de renouvellement (7 jours). */
    public static void writeSession(HttpServletResponse response, String token, String refreshToken) {
        write(response, "jwt", token, "/api", 3600);
        if (refreshToken != null) {
            write(response, "refresh_token", refreshToken, "/api/auth/refresh", 7L * 24 * 60 * 60);
        }
    }

    public static void clearSession(HttpServletResponse response) {
        write(response, "jwt", "", "/api", 0);
        write(response, "refresh_token", "", "/api/auth/refresh", 0);
    }

    private static void write(HttpServletResponse response, String name, String value, String path, long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(path)
                .maxAge(maxAgeSeconds)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
