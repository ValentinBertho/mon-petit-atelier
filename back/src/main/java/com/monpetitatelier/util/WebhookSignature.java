package com.monpetitatelier.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Vérifie la signature des webhooks Resend (format Svix) : en-têtes {@code svix-id},
 * {@code svix-timestamp}, {@code svix-signature} ; HMAC-SHA256 de {@code id.timestamp.corps}
 * avec le secret {@code whsec_…} décodé en base64. Écrit à la main pour ne pas ajouter de dépendance.
 */
public final class WebhookSignature {

    /** Écart toléré entre l'horodatage signé et l'horloge du serveur (rejeu). */
    static final long TOLERANCE_SECONDS = 5 * 60;

    private WebhookSignature() {
    }

    public static boolean isValid(String secret, String id, String timestamp, String signatureHeader,
                                  String body, long nowEpochSeconds) {
        if (secret == null || secret.isBlank() || id == null || timestamp == null
                || signatureHeader == null || body == null) {
            return false;
        }
        long ts;
        try {
            ts = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            return false;
        }
        if (Math.abs(nowEpochSeconds - ts) > TOLERANCE_SECONDS) {
            return false;
        }
        byte[] expected;
        try {
            String raw = secret.trim();
            if (raw.startsWith("whsec_")) {
                raw = raw.substring("whsec_".length());
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(Base64.getDecoder().decode(raw), "HmacSHA256"));
            expected = mac.doFinal((id + "." + timestamp.trim() + "." + body).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
        // L'en-tête peut porter plusieurs signatures (rotation du secret) : « v1,xxx v1,yyy ».
        for (String part : signatureHeader.trim().split(" ")) {
            int comma = part.indexOf(',');
            if (comma < 0 || !"v1".equals(part.substring(0, comma))) {
                continue;
            }
            try {
                byte[] given = Base64.getDecoder().decode(part.substring(comma + 1));
                if (MessageDigest.isEqual(expected, given)) {
                    return true;
                }
            } catch (IllegalArgumentException ignored) {
                // signature mal formée : on passe à la suivante
            }
        }
        return false;
    }

    /** Signature au format de l'en-tête, pour les tests. */
    public static String sign(String secret, String id, String timestamp, String body) throws Exception {
        String raw = secret.startsWith("whsec_") ? secret.substring(6) : secret;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Base64.getDecoder().decode(raw), "HmacSHA256"));
        return "v1," + Base64.getEncoder().encodeToString(
                mac.doFinal((id + "." + timestamp + "." + body).getBytes(StandardCharsets.UTF_8)));
    }
}
