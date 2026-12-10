package com.monpetitatelier.service.admin;

import com.monpetitatelier.service.DatabaseResetService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.*;

/**
 * Ce que le cockpit compte : les ateliers réels. Les ateliers d'essai (sans inscription) et ceux
 * de la démonstration (seed) sont écartés de tous les indicateurs, signaux et du fil.
 */
@Component
@RequiredArgsConstructor
public class CockpitScope {

    private final JdbcTemplate jdbc;

    public Set<UUID> excludedGarageIds() {
        List<String> slugs = DatabaseResetService.TEST_GARAGE_SLUGS;
        String placeholders = String.join(", ", Collections.nCopies(slugs.size(), "?"));
        return new HashSet<>(jdbc.queryForList(
                "SELECT id FROM garages WHERE demo = TRUE OR slug IN (" + placeholders + ")",
                UUID.class, slugs.toArray()));
    }

    public Map<UUID, String> garageNames() {
        Map<UUID, String> names = new HashMap<>();
        jdbc.query("SELECT id, name FROM garages", rs -> { names.put(rs.getObject(1, UUID.class), rs.getString(2)); });
        return names;
    }

    /**
     * Date depuis laquelle une donnée est suivie : celle où sa migration a été appliquée. Avant,
     * la courbe est à zéro faute de données, pas d'activité. {@code null} si inconnue.
     */
    public LocalDate trackedSince(String changeSetId) {
        try {
            List<java.sql.Timestamp> dates = jdbc.queryForList(
                    "SELECT dateexecuted FROM databasechangelog WHERE id = ?", java.sql.Timestamp.class, changeSetId);
            return dates.isEmpty() || dates.get(0) == null ? null : dates.get(0).toLocalDateTime().toLocalDate();
        } catch (Exception e) {
            return null;
        }
    }
}
