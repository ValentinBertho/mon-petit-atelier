package com.monpetitatelier.service.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Garde la dernière version de l'application vue pour chaque compte (une colonne, pas un journal
 * de requêtes). La base n'est touchée qu'au changement de version ou une fois par jour.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AppVersionRecorder {

    static final Pattern VERSION = Pattern.compile("^\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$");

    private final JdbcTemplate jdbc;
    private final Map<UUID, String> lastRecorded = new ConcurrentHashMap<>();

    public static boolean isValid(String version) {
        return version != null && VERSION.matcher(version).matches();
    }

    public void touch(UUID userId, String version, LocalDate today) {
        if (userId == null || !isValid(version)) return;
        String key = version + "@" + today;
        if (key.equals(lastRecorded.get(userId))) return;
        try {
            jdbc.update("UPDATE users SET app_version = ?, app_version_seen_at = ? WHERE id = ?",
                    version, Timestamp.valueOf(LocalDateTime.now()), userId);
            lastRecorded.put(userId, key);
        } catch (Exception e) {
            log.warn("[VERSION] Version non enregistrée : {}", e.getClass().getSimpleName());
        }
    }

    /** Compare deux versions « 1.2.3 » : négatif si a est plus ancienne. */
    public static int compare(String a, String b) {
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int c = Integer.compare(Integer.parseInt(x[i]), Integer.parseInt(y[i]));
            if (c != 0) return c;
        }
        return 0;
    }
}
