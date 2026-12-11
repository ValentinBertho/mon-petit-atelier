package com.monpetitatelier.service.admin;

import com.monpetitatelier.util.SignupSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * D'où viennent les ateliers et ce que donnent les essais sans inscription. Lu hors transaction,
 * chaque bloc à part : le contrôleur rend une erreur pour le bloc qui échoue, pas pour les autres.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GrowthService {

    /** Un atelier est « actif à 30 jours » s'il a servi entre le 24e et le 30e jour après son ouverture. */
    static final int ACTIVE_AT_DAYS = 30;
    static final int ACTIVE_WINDOW_DAYS = 7;
    static final int TRIAL_PERIOD_DAYS = 90;

    private final JdbcTemplate jdbc;
    private final CockpitScope scope;

    record Request(String referral, String campaign, UUID garageId, LocalDateTime openedAt) {}

    /** Demandes, ateliers ouverts et ateliers actifs à 30 jours, par origine puis par campagne. */
    public Map<String, Object> origins() {
        List<Request> requests = requests();
        Map<UUID, Set<LocalDate>> activity = activityDays();
        LocalDate today = LocalDate.now();

        Map<String, Row> byReferral = new LinkedHashMap<>();
        SignupSource.REFERRALS.keySet().forEach(k -> byReferral.put(k, new Row(k, SignupSource.label(k))));
        byReferral.put("", new Row("", SignupSource.label(null)));
        Map<String, Row> byCampaign = new TreeMap<>();

        for (Request r : requests) {
            Row row = byReferral.get(r.referral() == null ? "" : r.referral());
            if (row == null) row = byReferral.get("");
            add(row, r, activity, today);
            if (r.campaign() != null) {
                add(byCampaign.computeIfAbsent(r.campaign(), c -> new Row(c, c)), r, activity, today);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("referrals", byReferral.values().stream().filter(row -> row.requests > 0).map(Row::toMap).toList());
        result.put("campaigns", byCampaign.values().stream().map(Row::toMap).toList());
        result.put("total", requests.size());
        result.put("trackedSince", scope.trackedSince("084-admin-growth"));
        return result;
    }

    /** Entonnoir des essais des 90 derniers jours : essais, essais utilisés, demandes, ateliers actifs. */
    public Map<String, Object> trials() {
        LocalDateTime since = LocalDateTime.now().minusDays(TRIAL_PERIOD_DAYS);
        Map<String, long[]> byType = new LinkedHashMap<>();
        byType.put("AUTO", new long[4]);
        byType.put("CYCLE", new long[4]);
        Map<String, String> typeOfToken = new HashMap<>();
        // Essai encore en cours : utilisé ou non se lit sur ses documents, après la lecture des essais.
        Map<UUID, LocalDateTime> liveTrials = new HashMap<>();
        Map<UUID, long[]> liveCounts = new HashMap<>();

        jdbc.query("""
                SELECT t.trial_token, t.garage_type, t.used, t.garage_id, t.created_at FROM demo_trials t
                WHERE t.created_at >= ?
                """, rs -> {
                    String type = "CYCLE".equals(rs.getString(2)) ? "CYCLE" : "AUTO";
                    typeOfToken.put(rs.getString(1), type);
                    long[] counts = byType.get(type);
                    counts[0]++;
                    boolean used = rs.getBoolean(3);
                    UUID liveGarage = rs.getObject(4, UUID.class);
                    if (!used && liveGarage != null) {
                        liveTrials.put(liveGarage, rs.getTimestamp(5).toLocalDateTime());
                        liveCounts.put(liveGarage, counts);
                    } else if (used) {
                        counts[1]++;
                    }
                }, Timestamp.valueOf(since));
        liveTrials.forEach((garageId, openedAt) -> {
            if (liveTrialUsed(garageId, openedAt)) liveCounts.get(garageId)[1]++;
        });

        Set<UUID> active = activeGarages(LocalDate.now().minusDays(ACTIVE_WINDOW_DAYS * 2L));
        jdbc.query("""
                SELECT r.trial_token, u.garage_id FROM workshop_creation_requests r
                LEFT JOIN users u ON LOWER(u.email) = LOWER(r.email) AND u.role = 'GARAGE_OWNER'
                WHERE r.trial_token IS NOT NULL
                """, rs -> {
                    String type = typeOfToken.get(rs.getString(1));
                    if (type == null) return;
                    long[] counts = byType.get(type);
                    counts[2]++;
                    UUID garageId = rs.getObject(2, UUID.class);
                    if (garageId != null && active.contains(garageId)) counts[3]++;
                });

        long[] total = new long[4];
        List<Map<String, Object>> types = new ArrayList<>();
        byType.forEach((type, c) -> {
            for (int i = 0; i < 4; i++) total[i] += c[i];
            types.add(funnel(type, "CYCLE".equals(type) ? "Atelier vélo" : "Garage auto", c));
        });
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("periodDays", TRIAL_PERIOD_DAYS);
        result.put("total", funnel("ALL", "Tous les essais", total));
        result.put("byType", types);
        result.put("trackedSince", scope.trackedSince("084-admin-growth"));
        return result;
    }

    // ── Lectures ────────────────────────────────────────────────────────────

    private List<Request> requests() {
        Set<UUID> excluded = scope.excludedGarageIds();
        List<Request> list = new ArrayList<>();
        jdbc.query("""
                SELECT r.referral, r.campaign, g.id, g.created_at FROM workshop_creation_requests r
                LEFT JOIN users u ON LOWER(u.email) = LOWER(r.email) AND u.role = 'GARAGE_OWNER'
                LEFT JOIN garages g ON g.id = u.garage_id AND g.demo = FALSE
                """, rs -> {
                    UUID garageId = rs.getObject(3, UUID.class);
                    if (garageId != null && excluded.contains(garageId)) garageId = null;
                    Timestamp opened = rs.getTimestamp(4);
                    list.add(new Request(rs.getString(1), rs.getString(2), garageId,
                            garageId == null || opened == null ? null : opened.toLocalDateTime()));
                });
        return list;
    }

    /** Jours d'activité des membres d'atelier (suivi quotidien et connexions du journal). */
    private Map<UUID, Set<LocalDate>> activityDays() {
        Map<UUID, Set<LocalDate>> days = new HashMap<>();
        jdbc.query("SELECT garage_id, activity_day FROM staff_activity_days",
                rs -> { days.computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate()); });
        jdbc.query("""
                SELECT DISTINCT u.garage_id, CAST(a.created_at AS DATE) FROM audit_logs a JOIN users u ON u.id = a.user_id
                WHERE a.action = 'AUTH:LOGIN_SUCCESS' AND u.garage_id IS NOT NULL
                  AND u.role IN ('GARAGE_OWNER', 'MECHANIC')
                """,
                rs -> { days.computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate()); });
        return days;
    }

    private Set<UUID> activeGarages(LocalDate since) {
        return new HashSet<>(jdbc.queryForList(
                "SELECT DISTINCT garage_id FROM staff_activity_days WHERE activity_day >= ?", UUID.class,
                java.sql.Date.valueOf(since)));
    }

    /**
     * Un essai est « utilisé » si le visiteur a fait au moins une action métier (devis, OR, facture,
     * client, véhicule…) : elles sont journalisées avec l'atelier, ce que le remplissage de
     * l'atelier d'essai ne fait pas. Les dates des documents d'exemple ne disent rien : elles sont
     * posées relativement à la journée.
     */
    public static final String TRIAL_USED_SQL = """
            SELECT COUNT(*) FROM audit_logs
            WHERE garage_id = ? AND created_at >= ? AND action NOT LIKE 'AUTH:%'
            """;

    private boolean liveTrialUsed(UUID garageId, LocalDateTime openedAt) {
        Long n = jdbc.queryForObject(TRIAL_USED_SQL, Long.class, garageId, Timestamp.valueOf(openedAt));
        return n != null && n > 0;
    }

    // ── Calculs ─────────────────────────────────────────────────────────────

    static boolean activeAt30Days(LocalDateTime openedAt, Set<LocalDate> days) {
        if (openedAt == null || days == null) return false;
        LocalDate end = openedAt.toLocalDate().plusDays(ACTIVE_AT_DAYS);
        LocalDate start = end.minusDays(ACTIVE_WINDOW_DAYS - 1L);
        return days.stream().anyMatch(d -> !d.isBefore(start) && !d.isAfter(end));
    }

    private static void add(Row row, Request r, Map<UUID, Set<LocalDate>> activity, LocalDate today) {
        row.requests++;
        if (r.garageId() == null) return;
        row.opened++;
        if (r.openedAt() != null && !r.openedAt().toLocalDate().plusDays(ACTIVE_AT_DAYS).isAfter(today)) {
            row.eligible++;
            if (activeAt30Days(r.openedAt(), activity.get(r.garageId()))) row.active++;
        }
    }

    private static Map<String, Object> funnel(String key, String label, long[] c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("trials", c[0]);
        m.put("used", c[1]);
        m.put("requests", c[2]);
        m.put("activeGarages", c[3]);
        return m;
    }

    static final class Row {
        final String key;
        final String label;
        long requests;
        long opened;
        long eligible;
        long active;

        Row(String key, String label) {
            this.key = key;
            this.label = label;
        }

        Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", key);
            m.put("label", label);
            m.put("requests", requests);
            m.put("opened", opened);
            m.put("eligible", eligible);
            m.put("activeAt30Days", active);
            return m;
        }
    }
}
