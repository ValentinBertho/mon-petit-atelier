package com.monpetitatelier.service.admin;

import com.monpetitatelier.service.AdminInboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Signaux à traiter et fil des dernières heures du cockpit. Chaque source de signaux est lue à
 * part : si l'une échoue, son nom est rendu dans {@code unavailable} et les autres s'affichent.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CockpitSignalService {

    static final int REQUEST_PENDING_HOURS = 24;
    static final int REQUEST_URGENT_HOURS = 72;
    static final int NEVER_CONNECTED_DAYS = 3;
    static final int SILENT_DAYS = 14;
    static final int ONBOARDING_DAYS = 7;
    /** Au-delà, un atelier n'est plus « nouveau » ni « récemment silencieux » : il sort des signaux. */
    static final int LOOKBACK_DAYS = 60;
    static final int ERROR_SPIKE_PER_HOUR = 10;

    private final JdbcTemplate jdbc;
    private final CockpitScope scope;
    private final CockpitHealthService healthService;
    private final AdminInboxService inboxService;

    // ── Signaux ─────────────────────────────────────────────────────────────

    public Map<String, Object> signals() {
        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> signals = new ArrayList<>();
        List<String> unavailable = new ArrayList<>();
        Set<UUID> excluded = safe(scope::excludedGarageIds, Set.of());

        collect("Demandes d'atelier", unavailable, () -> pendingRequests(now, signals));
        collect("Ateliers sans première connexion", unavailable, () -> neverConnected(now, excluded, signals));
        collect("Ateliers silencieux", unavailable, () -> silentGarages(now.toLocalDate(), excluded, signals));
        collect("Démarrages non terminés", unavailable, () -> onboardingPending(now, excluded, signals));
        collect("E-mails en échec", unavailable, () -> failedEmails(now, signals));
        collect("Messagerie", unavailable, () -> unreadMessages(signals));
        collect("Tâches planifiées", unavailable, () -> lateTasks(signals));
        collect("Erreurs serveur", unavailable, () -> errorSpike(now, signals));
        collect("Rappels de suivi", unavailable, () -> dueReminders(now.toLocalDate(), signals));
        collect("Retours des utilisateurs", unavailable, () -> newFeedback(signals));

        signals.sort(Comparator
                .comparing((Map<String, Object> s) -> "urgent".equals(s.get("severity")) ? 0 : 1)
                .thenComparing(s -> (String) s.get("since"), Comparator.nullsLast(Comparator.naturalOrder())));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("signals", signals);
        result.put("unavailable", unavailable);
        return result;
    }

    private void pendingRequests(LocalDateTime now, List<Map<String, Object>> out) {
        jdbc.query("""
                SELECT id, workshop_name, city, created_at FROM workshop_creation_requests
                WHERE status = 'PENDING' AND created_at < ? ORDER BY created_at
                """, rs -> {
                    LocalDateTime at = rs.getTimestamp(4).toLocalDateTime();
                    long hours = ChronoUnit.HOURS.between(at, now);
                    String city = rs.getString(3);
                    out.add(signal(hours >= REQUEST_URGENT_HOURS ? "urgent" : "normal", "workshop_request",
                            "Demande d'atelier en attente : " + rs.getString(2),
                            (city == null || city.isBlank() ? "" : city + " · ") + "reçue il y a " + ago(hours),
                            at, "/admin/workshop-requests", "Voir les demandes"));
                }, Timestamp.valueOf(now.minusHours(REQUEST_PENDING_HOURS)));
    }

    private void neverConnected(LocalDateTime now, Set<UUID> excluded, List<Map<String, Object>> out) {
        jdbc.query("""
                SELECT g.id, g.name, g.created_at FROM garages g
                WHERE g.active = TRUE AND g.demo = FALSE AND g.created_at < ? AND g.created_at >= ?
                  AND NOT EXISTS (SELECT 1 FROM staff_activity_days s WHERE s.garage_id = g.id)
                  AND NOT EXISTS (SELECT 1 FROM audit_logs a JOIN users u ON u.id = a.user_id
                                  WHERE u.garage_id = g.id AND a.action = 'AUTH:LOGIN_SUCCESS')
                ORDER BY g.created_at
                """, rs -> {
                    UUID id = rs.getObject(1, UUID.class);
                    if (excluded.contains(id)) return;
                    LocalDateTime at = rs.getTimestamp(3).toLocalDateTime();
                    out.add(signal("normal", "never_connected",
                            rs.getString(2) + " ne s'est jamais connecté",
                            "Atelier ouvert il y a " + ago(ChronoUnit.HOURS.between(at, now)),
                            at, "/admin/garages/" + id, "Ouvrir la fiche"));
                },
                Timestamp.valueOf(now.minusDays(NEVER_CONNECTED_DAYS)),
                Timestamp.valueOf(now.minusDays(LOOKBACK_DAYS)));
    }

    private void silentGarages(LocalDate today, Set<UUID> excluded, List<Map<String, Object>> out) {
        Map<UUID, LocalDate> lastActivity = new HashMap<>();
        LocalDate since = today.minusDays(LOOKBACK_DAYS);
        jdbc.query("SELECT garage_id, MAX(activity_day) FROM staff_activity_days WHERE activity_day >= ? GROUP BY garage_id",
                rs -> { lastActivity.merge(rs.getObject(1, UUID.class), rs.getDate(2).toLocalDate(), this::max); },
                Date.valueOf(since));
        jdbc.query("""
                SELECT u.garage_id, MAX(a.created_at) FROM audit_logs a JOIN users u ON u.id = a.user_id
                WHERE a.created_at >= ? AND u.garage_id IS NOT NULL AND u.role IN ('GARAGE_OWNER', 'MECHANIC')
                  AND a.action NOT IN ('AUTH:LOGIN_FAILED', 'AUTH:MFA_FAILED')
                  AND (a.detail IS NULL OR a.detail NOT LIKE '%via l''admin %')
                GROUP BY u.garage_id
                """,
                rs -> { lastActivity.merge(rs.getObject(1, UUID.class), rs.getTimestamp(2).toLocalDateTime().toLocalDate(), this::max); },
                Timestamp.valueOf(since.atStartOfDay()));
        if (lastActivity.isEmpty()) return;
        Map<UUID, String> names = scope.garageNames();
        Set<UUID> active = new HashSet<>(jdbc.queryForList("SELECT id FROM garages WHERE active = TRUE", UUID.class));
        lastActivity.forEach((garageId, last) -> {
            if (excluded.contains(garageId) || !active.contains(garageId)) return;
            long days = ChronoUnit.DAYS.between(last, today);
            if (days < SILENT_DAYS) return;
            out.add(signal("normal", "silent_garage",
                    names.getOrDefault(garageId, "Un atelier") + " n'utilise plus l'outil",
                    "Dernière activité il y a " + days + " jours",
                    last.atStartOfDay(), "/admin/garages/" + garageId, "Ouvrir la fiche"));
        });
    }

    private void onboardingPending(LocalDateTime now, Set<UUID> excluded, List<Map<String, Object>> out) {
        jdbc.query("""
                SELECT id, name, created_at FROM garages
                WHERE active = TRUE AND demo = FALSE AND onboarding_completed = FALSE
                  AND created_at < ? AND created_at >= ? ORDER BY created_at
                """, rs -> {
                    UUID id = rs.getObject(1, UUID.class);
                    if (excluded.contains(id)) return;
                    LocalDateTime at = rs.getTimestamp(3).toLocalDateTime();
                    out.add(signal("normal", "onboarding",
                            rs.getString(2) + " n'a pas terminé son démarrage",
                            "Atelier ouvert il y a " + ago(ChronoUnit.HOURS.between(at, now)),
                            at, "/admin/garages/" + id, "Ouvrir la fiche"));
                },
                Timestamp.valueOf(now.minusDays(ONBOARDING_DAYS)),
                Timestamp.valueOf(now.minusDays(LOOKBACK_DAYS)));
    }

    private void failedEmails(LocalDateTime now, List<Map<String, Object>> out) {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT COUNT(*) AS n, MIN(created_at) AS first FROM email_queue WHERE status = 'FAILED' AND created_at >= ?",
                Timestamp.valueOf(now.minusHours(24)));
        long n = ((Number) row.get("n")).longValue();
        if (n == 0) return;
        LocalDateTime first = row.get("first") instanceof Timestamp t ? t.toLocalDateTime() : now;
        out.add(signal(n >= 5 ? "urgent" : "normal", "failed_emails",
                n + (n == 1 ? " e-mail en échec" : " e-mails en échec") + " depuis 24 h",
                "Après trois tentatives d'envoi", first, "/admin/communications", "Voir le journal"));
    }

    private void unreadMessages(List<Map<String, Object>> out) {
        long unread = inboxService.unreadCount();
        if (unread == 0) return;
        Timestamp oldest = jdbc.queryForObject(
                "SELECT MIN(last_message_at) FROM admin_conversations WHERE unread_count > 0 AND archived = FALSE",
                Timestamp.class);
        out.add(signal("normal", "unread_messages",
                unread + (unread == 1 ? " message non lu" : " messages non lus"),
                "Dans la messagerie", oldest == null ? null : oldest.toLocalDateTime(),
                "/admin/messagerie", "Ouvrir la messagerie"));
    }

    private void lateTasks(List<Map<String, Object>> out) {
        for (ScheduledTaskMonitor.Result r : healthService.lateTasks()) {
            LocalDateTime expected = r.expectedRun() == null ? null
                    : LocalDateTime.ofInstant(r.expectedRun(), ZoneId.systemDefault());
            out.add(signal("urgent", "late_task", "Tâche en retard : " + r.task().label(),
                    r.lastRun() == null ? "Jamais passée" : "N'est pas passée à l'heure prévue",
                    expected, null, null));
        }
    }

    private void errorSpike(LocalDateTime now, List<Map<String, Object>> out) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM server_errors WHERE created_at >= ?", Long.class,
                Timestamp.valueOf(now.minusHours(1)));
        if (n == null || n < ERROR_SPIKE_PER_HOUR) return;
        out.add(signal("urgent", "error_spike", "Pic d'erreurs : " + n + " erreurs serveur en 1 h",
                "Voir le détail dans la ligne de santé", now.minusHours(1), null, null));
    }

    // ── Fil des dernières heures ────────────────────────────────────────────

    public List<Map<String, Object>> feed(int hours, String category) {
        LocalDateTime since = LocalDateTime.now().minusHours(hours);
        Set<UUID> excluded = scope.excludedGarageIds();
        Map<UUID, String> names = scope.garageNames();
        Map<String, FeedGroup> groups = new LinkedHashMap<>();

        jdbc.query("""
                SELECT action, garage_id, created_at FROM audit_logs
                WHERE created_at >= ? ORDER BY created_at DESC LIMIT 5000
                """, rs -> {
                    String action = rs.getString(1);
                    FeedPhrasebook.Phrase phrase = FeedPhrasebook.phraseFor(action);
                    if (phrase == null) return;
                    UUID garageId = rs.getObject(2, UUID.class);
                    boolean trial = "AUTH:DEMO_SANDBOX_STARTED".equals(action);
                    if (garageId != null && excluded.contains(garageId) && !trial) return;
                    UUID groupGarage = trial ? null : garageId;
                    String key = action + "|" + groupGarage;
                    FeedGroup group = groups.computeIfAbsent(key, k -> new FeedGroup(phrase, groupGarage));
                    group.add(rs.getTimestamp(3).toLocalDateTime());
                }, Timestamp.valueOf(since));

        List<Map<String, Object>> items = new ArrayList<>();
        groups.values().forEach(g -> items.add(feedItem(g.phrase.category(),
                FeedPhrasebook.sentence(g.garageId == null ? null : names.get(g.garageId), g.phrase, g.count),
                g.count, g.latest, g.garageId == null ? null : "/admin/garages/" + g.garageId)));

        jdbc.query("""
                SELECT workshop_name, city, created_at FROM workshop_creation_requests
                WHERE created_at >= ? ORDER BY created_at DESC
                """, rs -> {
                    String city = rs.getString(2);
                    items.add(feedItem(FeedPhrasebook.SIGNUPS, "Nouvelle demande d'atelier : " + rs.getString(1)
                                    + (city == null || city.isBlank() ? "" : " (" + city + ")"),
                            1, rs.getTimestamp(3).toLocalDateTime(), "/admin/workshop-requests"));
                }, Timestamp.valueOf(since));

        jdbc.query("SELECT id, name, created_at FROM garages WHERE created_at >= ? AND demo = FALSE",
                rs -> {
                    UUID id = rs.getObject(1, UUID.class);
                    if (excluded.contains(id)) return;
                    items.add(feedItem(FeedPhrasebook.SIGNUPS, "Atelier ouvert : " + rs.getString(2), 1,
                            rs.getTimestamp(3).toLocalDateTime(), "/admin/garages/" + id));
                }, Timestamp.valueOf(since));

        jdbc.query("""
                SELECT http_method, route, COUNT(*), MAX(created_at) FROM server_errors
                WHERE created_at >= ? GROUP BY http_method, route
                """, rs -> {
                    long n = rs.getLong(3);
                    String route = (rs.getString(1) == null ? "" : rs.getString(1) + " ")
                            + (rs.getString(2) == null ? "route inconnue" : rs.getString(2));
                    items.add(feedItem(FeedPhrasebook.TECHNICAL,
                            (n == 1 ? "1 erreur serveur : " : n + " erreurs serveur : ") + route,
                            n, rs.getTimestamp(4).toLocalDateTime(), null));
                }, Timestamp.valueOf(since));

        return items.stream()
                .filter(i -> category == null || category.isBlank() || category.equals(i.get("category")))
                .sorted(Comparator.comparing((Map<String, Object> i) -> (String) i.get("at")).reversed())
                .limit(150)
                .toList();
    }

    private static final class FeedGroup {
        final FeedPhrasebook.Phrase phrase;
        final UUID garageId;
        long count;
        LocalDateTime latest;

        FeedGroup(FeedPhrasebook.Phrase phrase, UUID garageId) {
            this.phrase = phrase;
            this.garageId = garageId;
        }

        void add(LocalDateTime at) {
            count++;
            if (latest == null || at.isAfter(latest)) latest = at;
        }
    }

    // ── Outils ──────────────────────────────────────────────────────────────

    private void dueReminders(LocalDate today, List<Map<String, Object>> out) {
        Map<UUID, String> names = scope.garageNames();
        jdbc.query("SELECT id, garage_id, due_date, text FROM admin_garage_reminders WHERE done_at IS NULL AND due_date <= ? ORDER BY due_date",
                rs -> {
                    LocalDate due = rs.getDate(3).toLocalDate();
                    long late = ChronoUnit.DAYS.between(due, today);
                    UUID garageId = rs.getObject(2, UUID.class);
                    out.add(signal(late >= 3 ? "urgent" : "normal", "reminder",
                            "Rappel : " + AccountHealthService.excerpt(rs.getString(4)),
                            names.getOrDefault(garageId, "Un atelier")
                                    + (late == 0 ? " · pour aujourd'hui" : " · prévu il y a " + late + (late > 1 ? " jours" : " jour")),
                            due.atStartOfDay(), "/admin/garages/" + garageId, "Ouvrir la fiche"));
                }, Date.valueOf(today));
    }

    private void newFeedback(List<Map<String, Object>> out) {
        jdbc.query("SELECT COUNT(*), MIN(created_at) FROM user_feedback WHERE status = 'NEW'", rs -> {
            long n = rs.getLong(1);
            if (n == 0) return;
            out.add(signal("normal", "feedback",
                    n + (n > 1 ? " retours d'utilisateurs à lire" : " retour d'utilisateur à lire"),
                    "Bugs, questions et suggestions envoyés depuis l'application",
                    rs.getTimestamp(2).toLocalDateTime(), "/admin/retours", "Lire les retours"));
        });
    }

    private void collect(String source, List<String> unavailable, Runnable run) {
        try {
            run.run();
        } catch (Exception e) {
            log.warn("[COCKPIT] Signaux « {} » indisponibles : {}", source, e.getMessage());
            unavailable.add(source);
        }
    }

    private static <T> T safe(java.util.function.Supplier<T> s, T fallback) {
        try {
            return s.get();
        } catch (Exception e) {
            return fallback;
        }
    }

    private LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    static String ago(long hours) {
        if (hours < 48) return hours + " h";
        return (hours / 24) + " jours";
    }

    private static String iso(LocalDateTime at) {
        return at == null ? null : at.atZone(ZoneId.systemDefault()).toOffsetDateTime().toString();
    }

    private static Map<String, Object> signal(String severity, String kind, String title, String detail,
                                              LocalDateTime since, String link, String linkLabel) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("severity", severity);
        s.put("kind", kind);
        s.put("title", title);
        s.put("detail", detail);
        s.put("since", iso(since));
        s.put("link", link);
        s.put("linkLabel", linkLabel);
        return s;
    }

    private static Map<String, Object> feedItem(String category, String text, long count, LocalDateTime at, String link) {
        Map<String, Object> i = new LinkedHashMap<>();
        i.put("category", category);
        i.put("text", text);
        i.put("count", count);
        i.put("at", iso(at));
        i.put("link", link);
        return i;
    }
}
