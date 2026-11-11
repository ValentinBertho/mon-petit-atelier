package com.monpetitatelier.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;
import java.util.UUID;

@Slf4j
@Component
public class JwtTokenProvider {

    private static final String DEFAULT_SECRET_SENTINEL = "default-dev-secret-key-change-in-production";

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration-ms}")
    private long jwtExpirationMs;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long jwtRefreshExpirationMs;

    @Value("${app.jwt.impersonation-expiration-ms:1800000}")
    private long jwtImpersonationExpirationMs;

    /**
     * Type du jeton remis après un mot de passe correct, quand un second facteur est exigé. Il ne
     * vaut que pour {@code /auth/mfa/*} : ni le filtre JWT ni {@code /auth/refresh} ne l'acceptent.
     */
    public static final String MFA_TYPE = "mfa";

    private static final long MFA_EXPIRATION_MS = 5 * 60 * 1000;

    /** Claim porteur de l'acteur réel d'une session usurpée (« actor », cf. RFC 8693 §4.1). */
    public static final String ACTOR_CLAIM = "act";

    private final Environment environment;
    private SecretKey signingKey;

    public JwtTokenProvider(Environment environment) {
        this.environment = environment;
    }

    @Value("${app.push.vapid-private-key:}")
    private String vapidPrivateKey;

    @Value("${app.encryption.field-key:}")
    private String fieldEncryptionKey;

    @PostConstruct
    public void init() {
        boolean isProd = Arrays.asList(environment.getActiveProfiles()).contains("prod");

        if (jwtSecret.contains(DEFAULT_SECRET_SENTINEL)) {
            if (isProd) {
                throw new IllegalStateException(
                        "[SECURITY] JWT_SECRET uses the insecure default value. " +
                        "Set the JWT_SECRET environment variable before starting in production.");
            }
            log.warn("[SECURITY] JWT_SECRET is the insecure default. Set JWT_SECRET env var before deploying to production!");
        }

        if (isProd) {
            if (vapidPrivateKey == null || vapidPrivateKey.isBlank()) {
                throw new IllegalStateException(
                        "[SECURITY] VAPID_PRIVATE_KEY is not set. Push notifications will be insecure.");
            }
            // Une clé absente OU mal formée désactive silencieusement le chiffrement dans
            // EncryptedStringConverter : VIN, plaques, IBAN et BIC seraient alors écrits en clair.
            // On refuse de démarrer plutôt que de laisser passer une base non chiffrée.
            if (fieldEncryptionKey == null || fieldEncryptionKey.isBlank()) {
                throw new IllegalStateException(
                        "[SECURITY] FIELD_ENCRYPTION_KEY is not set. Sensitive fields (VIN, plate, IBAN, BIC) "
                        + "would be stored as plaintext. Generate one with: openssl rand -hex 32");
            }
            if (!fieldEncryptionKey.matches("[0-9a-fA-F]{64}")) {
                throw new IllegalStateException(
                        "[SECURITY] FIELD_ENCRYPTION_KEY must be exactly 64 hexadecimal characters (256 bits). "
                        + "A malformed key silently disables encryption at rest.");
            }
        }

        signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Generates an access token for the given user.
     */
    public String generateToken(UserDetails userDetails) {
        return buildToken(userDetails, jwtExpirationMs, "access");
    }

    /**
     * Generates a refresh token with a longer expiry for the given user.
     */
    public String generateRefreshToken(UserDetails userDetails) {
        return buildToken(userDetails, jwtRefreshExpirationMs, "refresh");
    }

    /**
     * Jeton d'usurpation : authentifie {@code target} tout en conservant la trace de l'admin réel
     * dans le claim {@link #ACTOR_CLAIM}.
     *
     * <p>Volontairement court et <strong>non renouvelable</strong> : aucun refresh token n'est émis,
     * et {@code /auth/refresh} n'accepte que les jetons de type refresh. Une session d'usurpation
     * oubliée se ferme donc d'elle-même, elle ne peut pas être prolongée.
     */
    public String generateImpersonationToken(UserDetails target, String actorEmail) {
        Date now = new Date();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(target.getUsername())
                .claim("type", "access")
                .claim(ACTOR_CLAIM, actorEmail)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + jwtImpersonationExpirationMs))
                .signWith(signingKey)
                .compact();
    }

    /** Jeton intermédiaire de la double authentification, valable cinq minutes. */
    public String generateMfaToken(UserDetails userDetails) {
        return buildToken(userDetails, MFA_EXPIRATION_MS, MFA_TYPE);
    }

    /** True if the token is a valid, unexpired second-factor challenge token. */
    public boolean isMfaToken(String token) {
        return validateToken(token) && MFA_TYPE.equals(getTypeFromToken(token));
    }

    /** E-mail de l'admin à l'origine d'une session usurpée, ou {@code null} pour une session normale. */
    public String getActorFromToken(String token) {
        try {
            Object actor = Jwts.parser().verifyWith(signingKey).build()
                    .parseSignedClaims(token).getPayload().get(ACTOR_CLAIM);
            return actor != null ? actor.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    public long getImpersonationExpirationMs() {
        return jwtImpersonationExpirationMs;
    }

    /** Returns the token type claim ("access" or "refresh"), or null if absent/invalid. */
    public String getTypeFromToken(String token) {
        try {
            Object type = Jwts.parser().verifyWith(signingKey).build()
                    .parseSignedClaims(token).getPayload().get("type");
            return type != null ? type.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * True if the token is a valid access token (signature ok, not expired, type=access). Legacy
     * tokens without a type are tolerated; refresh and second-factor tokens never are.
     */
    public boolean isAccessToken(String token) {
        if (!validateToken(token)) return false;
        String type = getTypeFromToken(token);
        return !"refresh".equals(type) && !MFA_TYPE.equals(type);
    }

    /** True if the token is a valid refresh token (signature ok, not expired, type=refresh). */
    public boolean isRefreshToken(String token) {
        return validateToken(token) && "refresh".equals(getTypeFromToken(token));
    }

    /**
     * Extracts the username (email) from the given JWT token.
     */
    public String getUsernameFromToken(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    /**
     * Validates the given JWT token.
     *
     * @return true if the token is valid and not expired, false otherwise
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (SecurityException ex) {
            log.error("Invalid JWT signature: {}", ex.getMessage());
        } catch (MalformedJwtException ex) {
            log.error("Malformed JWT token: {}", ex.getMessage());
        } catch (ExpiredJwtException ex) {
            log.warn("Expired JWT token: {}", ex.getMessage());
        } catch (UnsupportedJwtException ex) {
            log.error("Unsupported JWT token: {}", ex.getMessage());
        } catch (IllegalArgumentException ex) {
            log.error("JWT claims string is empty: {}", ex.getMessage());
        }
        return false;
    }

    public String extractJtiFromToken(String token) {
        try {
            return Jwts.parser().verifyWith(signingKey).build()
                    .parseSignedClaims(token).getPayload().getId();
        } catch (Exception e) {
            return null;
        }
    }

    /** Instant d'émission du jeton ({@code iat}), ou {@code null} s'il est absent ou invalide. */
    public Instant getIssuedAtFromToken(String token) {
        try {
            Date iat = Jwts.parser().verifyWith(signingKey).build()
                    .parseSignedClaims(token).getPayload().getIssuedAt();
            return iat != null ? iat.toInstant() : null;
        } catch (Exception e) {
            return null;
        }
    }

    public LocalDateTime extractExpirationFromToken(String token) {
        try {
            Date exp = Jwts.parser().verifyWith(signingKey).build()
                    .parseSignedClaims(token).getPayload().getExpiration();
            if (exp == null) return null;
            return Instant.ofEpochMilli(exp.getTime()).atZone(ZoneId.systemDefault()).toLocalDateTime();
        } catch (Exception e) {
            return null;
        }
    }

    public UUID extractUserIdFromToken(String token) {
        try {
            String subject = getUsernameFromToken(token);
            return null; // subject is email, not UUID; caller can resolve if needed
        } catch (Exception e) {
            return null;
        }
    }

    private String buildToken(UserDetails userDetails, long expirationMs, String type) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(userDetails.getUsername())
                .claim("type", type)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(signingKey)
                .compact();
    }
}
