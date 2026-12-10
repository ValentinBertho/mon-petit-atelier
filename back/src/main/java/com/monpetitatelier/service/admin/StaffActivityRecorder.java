package com.monpetitatelier.service.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Note qu'un membre d'atelier a utilisé l'outil aujourd'hui (une ligne par personne et par jour).
 * La session dure 7 jours : sans cela, un atelier qui travaille tous les jours sans se
 * reconnecter paraîtrait inactif. La mémoire évite de toucher la base à chaque requête.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StaffActivityRecorder {

    private static final String INSERT_SQL = """
            INSERT INTO staff_activity_days (id, user_id, garage_id, activity_day, created_at, updated_at)
            SELECT ?, u.id, u.garage_id, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM users u
            WHERE u.id = ? AND u.garage_id IS NOT NULL AND u.role IN ('GARAGE_OWNER', 'MECHANIC')
            ON CONFLICT (user_id, activity_day) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;
    private final Map<UUID, LocalDate> lastRecorded = new ConcurrentHashMap<>();

    public void touch(UUID userId, LocalDate today) {
        if (userId == null || today.equals(lastRecorded.get(userId))) return;
        try {
            jdbcTemplate.update(INSERT_SQL, UUID.randomUUID(), today, userId);
            lastRecorded.put(userId, today);
        } catch (Exception e) {
            log.warn("[ACTIVITY] Jour d'activité non enregistré : {}", e.getClass().getSimpleName());
        }
    }
}
