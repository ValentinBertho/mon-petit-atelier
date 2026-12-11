package com.monpetitatelier.service.admin;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Répartition des versions de l'application vues ces 90 derniers jours, et membres d'atelier
 * restés sur une ancienne version (application installée pas rechargée). Les clients des ateliers
 * ne sont que comptés, jamais listés.
 */
@Service
@RequiredArgsConstructor
public class AppVersionService {

    static final int PERIOD_DAYS = 90;
    static final int OUTDATED_SEEN_DAYS = 30;

    private final JdbcTemplate jdbc;
    private final CockpitScope scope;

    record Seen(UUID userId, String name, String email, String role, UUID garageId, String version, LocalDateTime seenAt) {}

    public Map<String, Object> summary() {
        Set<UUID> excluded = scope.excludedGarageIds();
        Map<UUID, String> garages = scope.garageNames();
        List<Seen> seen = new ArrayList<>();
        jdbc.query("""
                SELECT id, first_name, last_name, email, role, garage_id, app_version, app_version_seen_at
                FROM users WHERE app_version IS NOT NULL AND app_version_seen_at >= ?
                """, rs -> {
                    UUID garageId = rs.getObject(6, UUID.class);
                    if (garageId != null && excluded.contains(garageId)) return;
                    String name = ((rs.getString(2) == null ? "" : rs.getString(2)) + " "
                            + (rs.getString(3) == null ? "" : rs.getString(3))).trim();
                    seen.add(new Seen(rs.getObject(1, UUID.class), name, rs.getString(4), rs.getString(5), garageId,
                            rs.getString(7), rs.getTimestamp(8).toLocalDateTime()));
                }, Timestamp.valueOf(LocalDateTime.now().minusDays(PERIOD_DAYS)));

        String latest = seen.stream().map(Seen::version).filter(AppVersionRecorder::isValid)
                .max(AppVersionRecorder::compare).orElse(null);

        Map<String, long[]> byVersion = new TreeMap<>((a, b) -> AppVersionRecorder.compare(b, a));
        for (Seen s : seen) {
            if (!AppVersionRecorder.isValid(s.version())) continue;
            long[] c = byVersion.computeIfAbsent(s.version(), v -> new long[3]);
            c[audience(s.role())]++;
        }
        List<Map<String, Object>> versions = new ArrayList<>();
        byVersion.forEach((version, c) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("version", version);
            m.put("latest", version.equals(latest));
            m.put("staff", c[0]);
            m.put("clients", c[1]);
            m.put("admins", c[2]);
            versions.add(m);
        });

        LocalDateTime recent = LocalDateTime.now().minusDays(OUTDATED_SEEN_DAYS);
        List<Map<String, Object>> outdated = latest == null ? List.of() : seen.stream()
                .filter(s -> audience(s.role()) == 0 && s.seenAt().isAfter(recent)
                        && AppVersionRecorder.isValid(s.version()) && AppVersionRecorder.compare(s.version(), latest) < 0)
                .sorted(Comparator.comparing(Seen::seenAt).reversed())
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("userId", s.userId());
                    m.put("name", s.name());
                    m.put("email", s.email());
                    m.put("role", s.role());
                    m.put("garageId", s.garageId());
                    m.put("garageName", s.garageId() == null ? null : garages.get(s.garageId()));
                    m.put("version", s.version());
                    m.put("seenAt", s.seenAt());
                    return m;
                }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("periodDays", PERIOD_DAYS);
        result.put("latest", latest);
        result.put("accounts", seen.size());
        result.put("versions", versions);
        result.put("outdated", outdated);
        result.put("trackedSince", scope.trackedSince("084-admin-growth"));
        return result;
    }

    /** 0 = membre d'atelier, 1 = client, 2 = admin. */
    private static int audience(String role) {
        if ("CLIENT".equals(role)) return 1;
        if ("ADMIN".equals(role)) return 2;
        return 0;
    }
}
