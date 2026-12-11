package com.monpetitatelier.service.admin;

import com.monpetitatelier.service.AdminInboxService;
import com.monpetitatelier.service.GeocodingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.function.Supplier;

/**
 * La ligne de santé du cockpit : API et base, erreurs serveur, tâches planifiées, e-mails,
 * réception des réponses, géocodage. Chaque élément est vérifié à part et, s'il ne peut pas
 * l'être, le dit (« inconnu ») au lieu de paraître sain. Hors transaction pour la même raison.
 */
@Service
@Slf4j
public class CockpitHealthService {

    public static final String OK = "ok";
    public static final String WARN = "warn";
    public static final String ERROR = "error";
    public static final String UNKNOWN = "unknown";

    /** À partir de ce nombre d'erreurs serveur en 24 h, la pastille passe au rouge. */
    static final int ERRORS_RED_THRESHOLD = 10;

    private final JdbcTemplate jdbc;
    private final AdminInboxService inboxService;
    private final GeocodingService geocodingService;
    private final CockpitScope scope;
    private final List<ScheduledTaskMonitor.Task> tasks;

    public CockpitHealthService(JdbcTemplate jdbc, AdminInboxService inboxService,
                                GeocodingService geocodingService, CockpitScope scope,
                                @Value("${app.demo-sandbox.cleanup-cron:0 7/15 * * * *}") String demoCleanupCron) {
        this.jdbc = jdbc;
        this.inboxService = inboxService;
        this.geocodingService = geocodingService;
        this.scope = scope;
        this.tasks = List.of(
                ScheduledTaskMonitor.Task.every("processEmailQueue", "File d'envoi des e-mails", Duration.ofMinutes(1)),
                ScheduledTaskMonitor.Task.every("cleanExpiredSlotReservations", "Créneaux réservés expirés", Duration.ofMinutes(5)),
                ScheduledTaskMonitor.Task.every("cleanupExpiredSlotHolds", "Créneaux bloqués expirés", Duration.ofMinutes(10)),
                ScheduledTaskMonitor.Task.cron("deleteExpiredDemoSandboxes", "Effacement des ateliers d'essai", demoCleanupCron),
                ScheduledTaskMonitor.Task.cron("sendAppointmentRemindersH2", "Rappels de RDV (2 h avant)", "0 55 * * * *"),
                ScheduledTaskMonitor.Task.cron("locateGarages", "Géocodage des ateliers", "0 23 * * * *"),
                ScheduledTaskMonitor.Task.cron("purgeExpiredClientData", "Purge RGPD", "0 30 1 * * *"),
                ScheduledTaskMonitor.Task.cron("purgeOldLogs", "Purge des journaux", "0 0 2 * * *"),
                ScheduledTaskMonitor.Task.cron("markOverdueInvoices", "Factures échues", "0 0 7 * * *"),
                ScheduledTaskMonitor.Task.cron("sendAppointmentRemindersJ1", "Rappels de RDV (veille)", "0 0 8 * * *"),
                ScheduledTaskMonitor.Task.cron("sendInvoiceUnpaidReminders", "Relances d'impayés", "0 30 8 * * *"),
                ScheduledTaskMonitor.Task.cron("sendQuoteExpirationReminders", "Devis qui expirent", "0 0 9 * * *"),
                ScheduledTaskMonitor.Task.cron("notifyGarageExpiredQuotes", "Devis expirés", "0 0 9 * * *"),
                ScheduledTaskMonitor.Task.cron("sendQuoteFollowups", "Relances de devis", "0 30 9 * * *"),
                ScheduledTaskMonitor.Task.cron("sendMotReminders", "Rappels de contrôle technique", "0 0 10 * * *"),
                ScheduledTaskMonitor.Task.cron("sendMaintenanceReminders", "Rappels d'entretien", "0 30 10 * * *"),
                ScheduledTaskMonitor.Task.cron("sendVehicleHealthReminders", "Relances du carnet de santé", "0 45 10 * * *"),
                ScheduledTaskMonitor.Task.cron("sendWeeklyGarageHealthReports", "Bilan hebdomadaire des ateliers", "0 0 8 * * MON"),
                ScheduledTaskMonitor.Task.cron("runAutomaticFollowUps", "Relances automatiques des ateliers", "0 15 10 * * *"),
                ScheduledTaskMonitor.Task.cron("freezeWeeklyKpis", "Historique hebdomadaire", "0 30 6 * * MON"),
                ScheduledTaskMonitor.Task.every("sendErrorAlerts", "Alertes d'incident", Duration.ofMinutes(5))
        );
    }

    public List<Map<String, Object>> health() {
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(check("api", "API et base", this::api));
        items.add(check("errors", "Erreurs serveur", this::errors));
        items.add(check("tasks", "Tâches planifiées", this::scheduledTasks));
        items.add(check("emails", "E-mails", this::emails));
        items.add(check("inbound", "Réponses reçues", this::inbound));
        items.add(check("geocoding", "Géocodage", this::geocoding));
        return items;
    }

    /** Tâches en retard, pour les signaux du cockpit. */
    public List<ScheduledTaskMonitor.Result> lateTasks() {
        return evaluateTasks().stream().filter(r -> r.state() == ScheduledTaskMonitor.State.LATE).toList();
    }

    record Check(String status, String summary, List<Map<String, Object>> details) {}

    private Map<String, Object> check(String key, String label, Supplier<Check> run) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        try {
            Check c = run.get();
            m.put("status", c.status());
            m.put("summary", c.summary());
            m.put("details", c.details());
        } catch (Exception e) {
            log.warn("[COCKPIT] Vérification {} impossible : {}", key, e.getMessage());
            m.put("status", UNKNOWN);
            m.put("summary", "Vérification impossible");
            m.put("details", List.of());
        }
        return m;
    }

    private Check api() {
        jdbc.queryForObject("SELECT 1", Integer.class);
        return new Check(OK, "Répond", List.of());
    }

    private Check errors() {
        LocalDateTime now = LocalDateTime.now();
        long last24h = count("SELECT COUNT(*) FROM server_errors WHERE created_at >= ?", now.minusHours(24));
        long previous = count("SELECT COUNT(*) FROM server_errors WHERE created_at >= ? AND created_at < ?",
                now.minusHours(48), now.minusHours(24));
        List<Map<String, Object>> details = new ArrayList<>();
        jdbc.query("""
                SELECT http_method, route, exception_type, created_at FROM server_errors
                WHERE created_at >= ? ORDER BY created_at DESC LIMIT 5
                """, rs -> {
                    String route = (rs.getString(1) == null ? "" : rs.getString(1) + " ")
                            + (rs.getString(2) == null ? "route inconnue" : rs.getString(2));
                    details.add(detail(route, rs.getString(3), rs.getTimestamp(4).toLocalDateTime(), ERROR));
                }, Timestamp.valueOf(now.minusHours(24)));
        String status = last24h == 0 ? OK : last24h < ERRORS_RED_THRESHOLD ? WARN : ERROR;
        String summary = (last24h == 0 ? "Aucune" : last24h + (last24h == 1 ? " erreur" : " erreurs"))
                + " en 24 h (veille : " + previous + ")";
        return new Check(status, summary, details);
    }

    private Check scheduledTasks() {
        List<ScheduledTaskMonitor.Result> results = evaluateTasks();
        long late = results.stream().filter(r -> r.state() == ScheduledTaskMonitor.State.LATE).count();
        List<Map<String, Object>> details = new ArrayList<>();
        for (ScheduledTaskMonitor.Result r : results) {
            String state = switch (r.state()) {
                case LATE -> "En retard";
                case WAITING -> "Pas encore passée depuis le démarrage";
                case ON_TIME -> "À l'heure";
            };
            LocalDateTime lastRun = r.lastRun() == null ? null
                    : LocalDateTime.ofInstant(r.lastRun(), ZoneId.systemDefault());
            details.add(detail(r.task().label(), state, lastRun,
                    r.state() == ScheduledTaskMonitor.State.LATE ? ERROR : OK));
        }
        String summary = late == 0 ? "Toutes à l'heure (" + results.size() + ")"
                : late + (late == 1 ? " tâche en retard" : " tâches en retard");
        return new Check(late == 0 ? OK : ERROR, summary, details);
    }

    private List<ScheduledTaskMonitor.Result> evaluateTasks() {
        Map<String, Instant> lastRuns = new HashMap<>();
        // ShedLock date les passages à l'heure UTC de la base (usingDbTime).
        jdbc.query("SELECT name, locked_at FROM shedlock", rs -> {
            Timestamp at = rs.getTimestamp(2);
            if (at != null) lastRuns.put(rs.getString(1), at.toLocalDateTime().toInstant(ZoneOffset.UTC));
        });
        Instant now = Instant.now();
        Instant startedAt = Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime());
        return tasks.stream()
                .map(t -> ScheduledTaskMonitor.evaluate(t, lastRuns.get(t.lockName()), now, startedAt, ZoneId.systemDefault()))
                .toList();
    }

    private Check emails() {
        LocalDateTime now = LocalDateTime.now();
        long failed = count("SELECT COUNT(*) FROM email_queue WHERE status = 'FAILED' AND created_at >= ?", now.minusHours(24));
        long stuck = count("SELECT COUNT(*) FROM email_queue WHERE status = 'PENDING' AND created_at < ?", now.minusMinutes(10));
        Timestamp lastSent = jdbc.queryForObject("SELECT MAX(sent_at) FROM email_queue WHERE status = 'SENT'", Timestamp.class);
        long sent24h = count("SELECT COUNT(*) FROM email_queue WHERE status = 'SENT' AND sent_at >= ?", now.minusHours(24));

        String status = OK;
        if (failed > 0 || stuck > 0) status = WARN;
        if (stuck > 0 && sent24h == 0) status = ERROR;

        List<Map<String, Object>> details = new ArrayList<>();
        details.add(detail("Envoyés en 24 h", String.valueOf(sent24h), null, OK));
        details.add(detail("En échec en 24 h", String.valueOf(failed), null, failed > 0 ? WARN : OK));
        details.add(detail("En attente depuis plus de 10 min", String.valueOf(stuck), null, stuck > 0 ? WARN : OK));
        details.add(detail("Dernier envoi réussi", lastSent == null ? "Jamais" : null,
                lastSent == null ? null : lastSent.toLocalDateTime(), OK));

        List<String> problems = new ArrayList<>();
        if (failed > 0) problems.add(failed + " en échec en 24 h");
        if (stuck > 0) problems.add(stuck + " en attente depuis plus de 10 min");
        String summary = problems.isEmpty() ? sent24h + " envoyés en 24 h, aucun échec" : String.join(", ", problems);
        return new Check(status, summary, details);
    }

    private Check inbound() {
        Timestamp last = jdbc.queryForObject(
                "SELECT MAX(created_at) FROM admin_messages WHERE direction = 'INBOUND'", Timestamp.class);
        List<Map<String, Object>> details = new ArrayList<>();
        details.add(detail("Dernière réponse reçue", last == null ? "Aucune pour l'instant" : null,
                last == null ? null : last.toLocalDateTime(), OK));
        if (!inboxService.receivingEnabled()) {
            return new Check(WARN, "Réception non réglée (domaine de réponse ou secret du webhook)", details);
        }
        return new Check(OK, last == null ? "Réglée, aucune réponse reçue pour l'instant" : "Réglée", details);
    }

    private Check geocoding() {
        if (!geocodingService.isEnabled()) {
            return new Check(UNKNOWN, "Désactivé sur ce serveur", List.of());
        }
        Set<UUID> excluded = scope.excludedGarageIds();
        List<Map<String, Object>> details = new ArrayList<>();
        jdbc.query("""
                SELECT id, name FROM garages
                WHERE active = TRUE AND latitude IS NULL AND address_line1 IS NOT NULL AND address_line1 <> ''
                """, rs -> {
                    if (!excluded.contains(rs.getObject(1, UUID.class))) {
                        details.add(detail(rs.getString(2), "Adresse non localisée", null, WARN));
                    }
                });
        return new Check(details.isEmpty() ? OK : WARN,
                details.isEmpty() ? "Tous les ateliers sont localisés"
                        : details.size() + (details.size() == 1 ? " atelier sans position" : " ateliers sans position"),
                details);
    }

    private long count(String sql, Object... args) {
        Object[] params = Arrays.stream(args)
                .map(a -> a instanceof LocalDateTime t ? Timestamp.valueOf(t) : a).toArray();
        Long n = jdbc.queryForObject(sql, Long.class, params);
        return n == null ? 0 : n;
    }

    static Map<String, Object> detail(String label, String value, LocalDateTime at, String status) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("label", label);
        d.put("value", value);
        d.put("at", at == null ? null : at.atZone(ZoneId.systemDefault()).toOffsetDateTime().toString());
        d.put("status", status);
        return d;
    }
}
