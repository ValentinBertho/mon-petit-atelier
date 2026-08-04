package com.monpetitatelier.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * JPA converter applying AES-256-GCM encryption at rest for sensitive personal data
 * (VIN, plate number, IBAN, BIC).
 *
 * Requires env var FIELD_ENCRYPTION_KEY = 64 hex characters (256-bit key).
 * When the key is absent the field is stored/read as plaintext (backward-compatible dev mode).
 * Encrypted values are prefixed with "ENC:" to allow transparent migration of legacy data.
 */
@Slf4j
@Component
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;
    private static final String PREFIX = "ENC:";

    private static byte[] keyBytes;

    @Value("${app.encryption.field-key:}")
    public void setFieldKey(String hex) {
        // La clé arrive souvent d'un secret monté en fichier ou d'un `docker run --env-file` :
        // un espace ou un retour à la ligne résiduel faisait échouer le contrôle de longueur et
        // désactivait silencieusement le déchiffrement — les écrans affichaient alors le
        // chiffré "ENC:..." à la place de la plaque ou du VIN.
        String key = hex == null ? "" : hex.trim();
        if (key.isBlank()) {
            log.warn("[SECURITY] FIELD_ENCRYPTION_KEY is not set — sensitive fields stored as plaintext.");
            keyBytes = null;
            return;
        }
        if (!key.matches("[0-9a-fA-F]{64}")) {
            log.error("[SECURITY] FIELD_ENCRYPTION_KEY must be exactly 64 hexadecimal chars (256 bits), "
                    + "got {} char(s). Encryption disabled — already encrypted values will stay unreadable.",
                    key.length());
            keyBytes = null;
            return;
        }
        keyBytes = hexToBytes(key);
    }

    /**
     * True when the value is still an encrypted payload, i.e. decryption did not happen
     * (key missing, malformed or rotated). Such a value must never reach the UI.
     */
    public static boolean isCiphertext(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    @Override
    public String convertToDatabaseColumn(String plaintext) {
        if (plaintext == null || keyBytes == null) return plaintext;
        // Valeur déjà chiffrée : elle provient d'une lecture qui n'a pas pu être déchiffrée.
        // La ré-chiffrer produirait un double chiffrement définitivement illisible.
        if (isCiphertext(plaintext)) return plaintext;
        try {
            byte[] iv = new byte[IV_LENGTH];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(TAG_LENGTH, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes());

            byte[] combined = new byte[IV_LENGTH + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
            System.arraycopy(ciphertext, 0, combined, IV_LENGTH, ciphertext.length);

            return PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            log.error("[SECURITY] Encryption failed: {}", e.getMessage());
            return plaintext;
        }
    }

    @Override
    public String convertToEntityAttribute(String dbValue) {
        if (dbValue == null || !dbValue.startsWith(PREFIX) || keyBytes == null) return dbValue;
        try {
            byte[] combined = Base64.getDecoder().decode(dbValue.substring(PREFIX.length()));
            byte[] iv = new byte[IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
            byte[] ciphertext = new byte[combined.length - IV_LENGTH];
            System.arraycopy(combined, IV_LENGTH, ciphertext, 0, ciphertext.length);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(TAG_LENGTH, iv));
            return new String(cipher.doFinal(ciphertext));
        } catch (Exception e) {
            log.error("[SECURITY] Decryption failed — returning raw value: {}", e.getMessage());
            return dbValue;
        }
    }

    private static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }
}
