package com.monpetitatelier.service.admin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/**
 * Suivi d'un atelier par l'équipe : score de santé de 0 à 100 avec ses raisons, et frise de vie du
 * compte. Tout est calculé à la lecture, en requêtes agrégées, depuis les tables existantes.
 * Chaque source est lue à part : une source illisible est nommée, elle ne compte jamais pour zéro
 * en silence.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountHealthService {

    static final int ACTIVITY_POINTS = 20;
    static final int DOCUMENT_POINTS = 20;
    static final int ONBOARDING_POINTS = 15;
    static final int BOOKING_POINTS = 15;
    static final int LEGAL_POINTS = 10;
    static final int EMAIL_POINTS = 10;
    static final int FEEDBACK_POINTS = 10;

    private final JdbcTemplate jdbc;

    /** Ce que le score lit pour un atelier. Rempli en lot pour tous les ateliers. */
    static final class Facts {
        Integer activeDays;          // jours d'utilisation sur les 7 derniers
        Long documents30;            // RDV, devis, OR, factures créés en 30 jours
        Boolean onboardingDone;
        Boolean hasHours;
        Boolean bookingModule;
        Boolean legalComplete;
        Boolean mediator;
        Long failedEmails30;
        Long openFeedback;
    }

    public record Reason(String key, String label, int points, int max, boolean ok, String detail) {
    }

    public record Score(UUID garageId, Integer score, List<Reason> reasons, List<String> unavailable) {
    }

    /** Score de tous les ateliers (liste des garages triée par score). */
    public List<Score> scores() {
        List<String> unavailable = new ArrayList<>();
        Map<UUID, Facts> facts = collectFacts(null, unavailable);
        List<Score> out = new ArrayList<>();
        facts.forEach((id, f) -> out.add(score(id, f, unavailable)));
        return out;
    }

    public Score score(UUID garageId) {
        List<String> unavailable = new ArrayList<>();
        Facts facts = collectFacts(garageId, unavailable).getOrDefault(garageId, new Facts());
        return score(garageId, facts, unavailable);
    }

    static Score score(UUID garageId, Facts f, List<String> unavailable) {
        List<Reason> reasons = new ArrayList<>();
        if (f.activeDays != null) {
            int d = f.activeDays;
            reasons.add(new Reason("activity", "Utilisation cette semaine", d >= 3 ? ACTIVITY_POINTS : d >= 1 ? ACTIVITY_POINTS / 2 : 0,
                    ACTIVITY_POINTS, d >= 3,
                    d == 0 ? "Personne de l'atelier n'est venu en 7 jours" : "Venu " + d + (d > 1 ? " jours" : " jour") + " sur 7"));
        }
        if (f.documents30 != null) {
            long n = f.documents30;
            reasons.add(new Reason("documents", "Documents des 30 derniers jours", n >= 10 ? DOCUMENT_POINTS : n >= 1 ? DOCUMENT_POINTS / 2 : 0,
                    DOCUMENT_POINTS, n >= 10,
                    n == 0 ? "Aucun RDV, devis, OR ni facture" : n + (n > 1 ? " RDV, devis, OR ou factures" : " RDV, devis, OR ou facture")));
        }
        if (f.onboardingDone != null) {
            reasons.add(new Reason("onboarding", "Démarrage terminé", f.onboardingDone ? ONBOARDING_POINTS : 0, ONBOARDING_POINTS,
                    f.onboardingDone, f.onboardingDone ? "Assistant de démarrage terminé" : "Assistant de démarrage pas terminé"));
        }
        if (f.hasHours != null && f.bookingModule != null) {
            boolean ok = f.hasHours && f.bookingModule;
            String detail = ok ? "Horaires saisis, réservation ouverte"
                    : !f.bookingModule ? "Module Agenda coupé" : "Aucun horaire : pas de créneau proposé";
            reasons.add(new Reason("booking", "Réservation en ligne en place", ok ? BOOKING_POINTS : 0, BOOKING_POINTS, ok, detail));
        }
        if (f.legalComplete != null && f.mediator != null) {
            boolean ok = f.legalComplete && f.mediator;
            String detail = ok ? "SIRET et médiateur renseignés"
                    : !f.legalComplete ? "SIRET manquant : aucune facture possible" : "Médiateur manquant : aucune facture possible";
            reasons.add(new Reason("legal", "Mentions légales et médiateur", ok ? LEGAL_POINTS : 0, LEGAL_POINTS, ok, detail));
        }
        if (f.failedEmails30 != null) {
            long n = f.failedEmails30;
            reasons.add(new Reason("emails", "E-mails envoyés sans échec", n == 0 ? EMAIL_POINTS : 0, EMAIL_POINTS, n == 0,
                    n == 0 ? "Aucun échec en 30 jours" : n + (n > 1 ? " e-mails en échec" : " e-mail en échec") + " en 30 jours"));
        }
        if (f.openFeedback != null) {
            long n = f.openFeedback;
            reasons.add(new Reason("feedback", "Retours traités", n == 0 ? FEEDBACK_POINTS : 0, FEEDBACK_POINTS, n == 0,
                    n == 0 ? "Aucun retour en attente" : n + (n > 1 ? " retours non traités" : " retour non traité")));
        }
        int max = reasons.stream().mapToInt(Reason::max).sum();
        int got = reasons.stream().mapToInt(Reason::points).sum();
        // Une raison illisible n'est pas comptée comme un échec : le score est ramené sur 100 avec ce
        // qui a pu être lu, et les sources manquantes sont nommées à côté.
        Integer value = max == 0 ? null : Math.round(got * 100f / max);
        return new Score(garageId, value, reasons, unavailable);
    }

    private Map<UUID, Facts> collectFacts(UUID only, List<String> unavailable) {
        Map<UUID, Facts> facts = new LinkedHashMap<>();
        String where = only != null ? " WHERE id = ?" : "";
        Object[] args = only != null ? new Object[]{only} : new Object[]{};
        jdbc.query("SELECT id, onboarding_completed, siret, mediator_name FROM garages" + where, rs -> {
            Facts f = new Facts();
            f.onboardingDone = rs.getBoolean(2);
            f.legalComplete = notBlank(rs.getString(3));
            f.mediator = notBlank(rs.getString(4));
            facts.put(rs.getObject(1, UUID.class), f);
        }, args);
        if (facts.isEmpty()) return facts;

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        read("Utilisation", unavailable, () -> {
            Map<UUID, Set<LocalDate>> days = new HashMap<>();
            jdbc.query("SELECT garage_id, activity_day FROM staff_activity_days WHERE activity_day >= ?",
                    rs -> { days.computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashSet<>()).add(rs.getDate(2).toLocalDate()); },
                    Date.valueOf(today.minusDays(6)));
            jdbc.query("""
                    SELECT u.garage_id, a.created_at FROM audit_logs a JOIN users u ON u.id = a.user_id
                    WHERE a.action = 'AUTH:LOGIN_SUCCESS' AND a.created_at >= ? AND u.garage_id IS NOT NULL
                      AND u.role IN ('GARAGE_OWNER', 'MECHANIC')
                    """,
                    rs -> { days.computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashSet<>()).add(rs.getTimestamp(2).toLocalDateTime().toLocalDate()); },
                    Timestamp.valueOf(today.minusDays(6).atStartOfDay()));
            facts.forEach((id, f) -> f.activeDays = days.getOrDefault(id, Set.of()).size());
        });
        read("Documents", unavailable, () -> {
            Map<UUID, Long> counts = new HashMap<>();
            jdbc.query("""
                    SELECT garage_id, COUNT(*) FROM (
                        SELECT garage_id, created_at FROM appointments
                        UNION ALL SELECT garage_id, created_at FROM quotes
                        UNION ALL SELECT garage_id, created_at FROM repair_orders
                        UNION ALL SELECT garage_id, created_at FROM invoices
                    ) d WHERE created_at >= ? GROUP BY garage_id
                    """, rs -> { counts.put(rs.getObject(1, UUID.class), rs.getLong(2)); },
                    Timestamp.valueOf(now.minusDays(30)));
            facts.forEach((id, f) -> f.documents30 = counts.getOrDefault(id, 0L));
        });
        read("Réservation en ligne", unavailable, () -> {
            Set<UUID> withHours = new HashSet<>(jdbc.queryForList(
                    "SELECT DISTINCT garage_id FROM availabilities WHERE active = TRUE", UUID.class));
            Set<UUID> withBooking = new HashSet<>(jdbc.queryForList(
                    "SELECT garage_id FROM garage_modules WHERE module = 'BOOKING' AND enabled = TRUE", UUID.class));
            facts.forEach((id, f) -> {
                f.hasHours = withHours.contains(id);
                f.bookingModule = withBooking.contains(id);
            });
        });
        read("E-mails", unavailable, () -> {
            Map<UUID, Long> counts = new HashMap<>();
            jdbc.query("SELECT garage_id, COUNT(*) FROM email_queue WHERE status = 'FAILED' AND created_at >= ? AND garage_id IS NOT NULL GROUP BY garage_id",
                    rs -> { counts.put(rs.getObject(1, UUID.class), rs.getLong(2)); }, Timestamp.valueOf(now.minusDays(30)));
            facts.forEach((id, f) -> f.failedEmails30 = counts.getOrDefault(id, 0L));
        });
        read("Retours", unavailable, () -> {
            Map<UUID, Long> counts = new HashMap<>();
            jdbc.query("SELECT garage_id, COUNT(*) FROM user_feedback WHERE status <> 'DONE' AND garage_id IS NOT NULL GROUP BY garage_id",
                    rs -> { counts.put(rs.getObject(1, UUID.class), rs.getLong(2)); });
            facts.forEach((id, f) -> f.openFeedback = counts.getOrDefault(id, 0L));
        });
        return facts;
    }

    // ── Frise de vie du compte ─────────────────────────────────────────────────

    public record TimelineEvent(String at, String kind, String text) {
    }

    public record Timeline(List<TimelineEvent> events, List<String> unavailable) {
    }

    public Timeline timeline(UUID garageId) {
        List<String> unavailable = new ArrayList<>();
        List<Object[]> raw = new ArrayList<>(); // {LocalDateTime, kind, text}

        read("Atelier", unavailable, () -> jdbc.query("SELECT created_at FROM garages WHERE id = ?",
                rs -> { raw.add(new Object[]{ts(rs.getTimestamp(1)), "opened", "Atelier ouvert sur la plateforme"}); }, garageId));
        read("Demande d'inscription", unavailable, () -> jdbc.query("""
                SELECT MIN(w.created_at) FROM workshop_creation_requests w
                WHERE LOWER(w.email) IN (SELECT LOWER(u.email) FROM users u WHERE u.garage_id = ? AND u.role = 'GARAGE_OWNER')
                """, rs -> {
                    if (rs.getTimestamp(1) != null) raw.add(new Object[]{ts(rs.getTimestamp(1)), "request", "Demande d'inscription reçue"});
                }, garageId));
        read("Connexions", unavailable, () -> {
            LocalDateTime first = null;
            for (Map<String, Object> row : jdbc.queryForList("""
                    SELECT MIN(a.created_at) AS at FROM audit_logs a JOIN users u ON u.id = a.user_id
                    WHERE a.action = 'AUTH:LOGIN_SUCCESS' AND u.garage_id = ? AND u.role IN ('GARAGE_OWNER', 'MECHANIC')
                    """, garageId)) {
                first = earliest(first, row.get("at"));
            }
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT MIN(activity_day) AS at FROM staff_activity_days WHERE garage_id = ?", garageId)) {
                first = earliest(first, row.get("at"));
            }
            if (first != null) raw.add(new Object[]{first, "first_login", "Première connexion de l'atelier"});
        });
        read("Premiers documents", unavailable, () -> {
            firstOf(raw, "SELECT MIN(created_at) FROM appointments WHERE garage_id = ?", garageId, "first_appointment", "Premier rendez-vous");
            firstOf(raw, "SELECT MIN(created_at) FROM quotes WHERE garage_id = ?", garageId, "first_quote", "Premier devis");
            firstOf(raw, "SELECT MIN(created_at) FROM repair_orders WHERE garage_id = ?", garageId, "first_repair_order", "Premier ordre de réparation");
            firstOf(raw, "SELECT MIN(created_at) FROM invoices WHERE garage_id = ? AND invoice_number IS NOT NULL", garageId, "first_invoice", "Première facture émise");
            firstOf(raw, "SELECT MIN(created_at) FROM appointments WHERE garage_id = ? AND booked_online = TRUE", garageId, "first_online_booking", "Première réservation en ligne");
        });
        read("Journal", unavailable, () -> jdbc.query("""
                SELECT created_at, action, detail FROM audit_logs
                WHERE (garage_id = ? AND action IN ('GARAGE:ONBOARDING_COMPLETED', 'GARAGE:DIRECTORY_LISTED',
                                                    'GARAGE:DIRECTORY_UNLISTED'))
                   OR (entity_id = ? AND action = 'ADMIN:GARAGE_MODULE_CHANGED')
                """, rs -> {
                    String action = rs.getString(2);
                    String text = switch (action) {
                        case "GARAGE:ONBOARDING_COMPLETED" -> "Démarrage terminé";
                        case "ADMIN:GARAGE_MODULE_CHANGED" -> "Module " + (rs.getString(3) == null ? "modifié" : rs.getString(3));
                        case "GARAGE:DIRECTORY_LISTED" -> "Inscrit à l'annuaire";
                        default -> "Retiré de l'annuaire";
                    };
                    raw.add(new Object[]{ts(rs.getTimestamp(1)), action.startsWith("ADMIN") ? "module" : "milestone", text});
                }, garageId, garageId.toString()));
        read("Notes", unavailable, () -> jdbc.query("SELECT created_at, body, author_name FROM admin_garage_notes WHERE garage_id = ?",
                rs -> { raw.add(new Object[]{ts(rs.getTimestamp(1)), "note",
                        "Note" + (rs.getString(3) != null ? " de " + rs.getString(3) : "") + " : " + excerpt(rs.getString(2))}); }, garageId));
        read("Rappels", unavailable, () -> jdbc.query("SELECT done_at, text FROM admin_garage_reminders WHERE garage_id = ? AND done_at IS NOT NULL",
                rs -> { raw.add(new Object[]{ts(rs.getTimestamp(1)), "reminder", "Rappel fait : " + excerpt(rs.getString(2))}); }, garageId));
        read("E-mails de l'équipe", unavailable, () -> jdbc.query("""
                SELECT m.created_at, m.direction, m.subject, m.status FROM admin_messages m
                JOIN admin_conversations c ON c.id = m.conversation_id WHERE c.garage_id = ?
                """, rs -> {
                    boolean inbound = "INBOUND".equals(rs.getString(2));
                    String text = (inbound ? "Réponse reçue : " : "FAILED".equals(rs.getString(4)) ? "E-mail non envoyé : " : "E-mail envoyé : ")
                            + excerpt(rs.getString(3));
                    raw.add(new Object[]{ts(rs.getTimestamp(1)), inbound ? "email_in" : "email_out", text});
                }, garageId));
        read("Retours", unavailable, () -> jdbc.query("SELECT created_at, subject FROM user_feedback WHERE garage_id = ?",
                rs -> { raw.add(new Object[]{ts(rs.getTimestamp(1)), "feedback", "Retour envoyé : " + excerpt(rs.getString(2))}); }, garageId));

        raw.removeIf(e -> e[0] == null);
        raw.sort(Comparator.comparing((Object[] e) -> (LocalDateTime) e[0]).reversed());
        List<TimelineEvent> events = raw.stream()
                .map(e -> new TimelineEvent(iso((LocalDateTime) e[0]), (String) e[1], (String) e[2]))
                .toList();
        return new Timeline(events, unavailable);
    }

    private void firstOf(List<Object[]> raw, String sql, UUID garageId, String kind, String text) {
        jdbc.query(sql, rs -> {
            if (rs.getTimestamp(1) != null) raw.add(new Object[]{ts(rs.getTimestamp(1)), kind, text});
        }, garageId);
    }

    private static LocalDateTime earliest(LocalDateTime current, Object value) {
        LocalDateTime candidate = value instanceof Timestamp t ? t.toLocalDateTime()
                : value instanceof Date d ? d.toLocalDate().atStartOfDay()
                : value instanceof LocalDate ld ? ld.atStartOfDay()
                : value instanceof LocalDateTime ldt ? ldt : null;
        if (candidate == null) return current;
        return current == null || candidate.isBefore(current) ? candidate : current;
    }

    private void read(String source, List<String> unavailable, Runnable run) {
        try {
            run.run();
        } catch (RuntimeException e) {
            log.warn("[ACCOUNT] Source illisible ({}) : {}", source, e.getMessage());
            unavailable.add(source);
        }
    }

    private static LocalDateTime ts(Timestamp t) {
        return t == null ? null : t.toLocalDateTime();
    }

    private static String iso(LocalDateTime at) {
        return at == null ? null : at.atZone(ZoneId.systemDefault()).toOffsetDateTime().toString();
    }

    static String excerpt(String text) {
        if (text == null) return "";
        String flat = text.replaceAll("\\s+", " ").strip();
        return flat.length() <= 90 ? flat : flat.substring(0, 89).stripTrailing() + "…";
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
