package com.monpetitatelier.service.admin;

import com.monpetitatelier.entity.AdminKpiTarget;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.AdminKpiTargetRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;

/**
 * Les six indicateurs du cockpit : valeur des 7 derniers jours, écart avec les 7 jours d'avant,
 * courbe de 12 semaines et cible. Ateliers de démonstration et d'essai exclus. Chaque indicateur
 * est calculé à part : s'il échoue, il le dit, les autres s'affichent.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CockpitKpiService {

    public static final List<String> KEYS = List.of(
            "active_garages", "workshop_requests", "started_garages",
            "online_bookings", "invoices_issued", "server_errors");

    private final JdbcTemplate jdbc;
    private final CockpitScope scope;
    private final AdminKpiTargetRepository targetRepository;

    record Values(double[] series, String secondary, LocalDate trackedSince) {}

    /**
     * Volontairement hors transaction : sur PostgreSQL, une requête en échec rendrait la
     * transaction inutilisable et ferait tomber les indicateurs suivants avec elle.
     */
    public List<Map<String, Object>> indicators() {
        LocalDate today = LocalDate.now();
        LocalDateTime from = WeeklySeries.firstDay(today).atStartOfDay();
        Set<UUID> excluded = scope.excludedGarageIds();
        Map<String, BigDecimal> targets = new HashMap<>();
        try {
            targetRepository.findAll().forEach(t -> targets.put(t.getKpiKey(), t.getTargetValue()));
        } catch (Exception e) {
            log.warn("[COCKPIT] Cibles illisibles : {}", e.getMessage());
        }

        List<Map<String, Object>> result = new ArrayList<>();
        result.add(indicator("active_garages", "Ateliers actifs", "count", "up",
                "Un membre de l'atelier a utilisé l'outil dans la semaine", targets,
                () -> activeGarages(today, from, excluded)));
        result.add(indicator("workshop_requests", "Demandes d'atelier", "count", "up",
                "Demandes reçues par le formulaire d'inscription", targets,
                () -> workshopRequests(today, from)));
        result.add(indicator("started_garages", "Ateliers démarrés", "count", "up",
                "Premier RDV, devis, OR ou facture de l'atelier", targets,
                () -> startedGarages(today, from, excluded)));
        result.add(indicator("online_bookings", "RDV réservés en ligne", "count", "up",
                "Réservations faites par les clients eux-mêmes", targets,
                () -> onlineBookings(today, from, excluded)));
        result.add(indicator("invoices_issued", "Montant facturé", "eur", "up",
                "Total TTC des factures émises par les ateliers", targets,
                () -> invoices(today, excluded)));
        result.add(indicator("server_errors", "Erreurs serveur", "count", "down",
                "Réponses 500 de l'API (la cible est un maximum)", targets,
                () -> serverErrors(today, from)));
        return result;
    }

    /**
     * Séries de 12 semaines arrêtées au jour {@code anchor} (inclus), pour figer l'historique
     * hebdomadaire. Un indicateur qui échoue est absent de la réponse.
     */
    public Map<String, double[]> seriesAt(LocalDate anchor) {
        LocalDateTime from = WeeklySeries.firstDay(anchor).atStartOfDay();
        Set<UUID> excluded = scope.excludedGarageIds();
        Map<String, Supplier<Values>> computations = new LinkedHashMap<>();
        computations.put("active_garages", () -> activeGarages(anchor, from, excluded));
        computations.put("workshop_requests", () -> workshopRequests(anchor, from));
        computations.put("started_garages", () -> startedGarages(anchor, from, excluded));
        computations.put("online_bookings", () -> onlineBookings(anchor, from, excluded));
        computations.put("invoices_issued", () -> invoices(anchor, excluded));
        computations.put("server_errors", () -> serverErrors(anchor, from));
        Map<String, double[]> result = new LinkedHashMap<>();
        computations.forEach((key, compute) -> {
            try {
                result.put(key, compute.get().series());
            } catch (Exception e) {
                log.warn("[COCKPIT] Historique de {} non calculé : {}", key, e.getMessage());
            }
        });
        return result;
    }

    public static String label(String key) {
        return switch (key) {
            case "active_garages" -> "Ateliers actifs";
            case "workshop_requests" -> "Demandes d'atelier";
            case "started_garages" -> "Ateliers démarrés";
            case "online_bookings" -> "RDV réservés en ligne";
            case "invoices_issued" -> "Montant facturé (€ TTC)";
            case "server_errors" -> "Erreurs serveur";
            default -> key;
        };
    }

    @Transactional
    public void setTarget(String key, BigDecimal value, String adminEmail) {
        if (!KEYS.contains(key)) throw new BadRequestException("Indicateur inconnu");
        Optional<AdminKpiTarget> existing = targetRepository.findByKpiKey(key);
        if (value == null) {
            existing.ifPresent(targetRepository::delete);
            return;
        }
        if (value.signum() < 0) throw new BadRequestException("La cible doit être positive");
        AdminKpiTarget target = existing.orElseGet(() -> AdminKpiTarget.builder().kpiKey(key).build());
        target.setTargetValue(value);
        target.setUpdatedBy(adminEmail);
        targetRepository.save(target);
    }

    private Map<String, Object> indicator(String key, String label, String unit, String better, String help,
                                          Map<String, BigDecimal> targets, Supplier<Values> compute) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("key", key);
        m.put("label", label);
        m.put("unit", unit);
        m.put("better", better);
        m.put("help", help);
        m.put("target", targets.get(key));
        try {
            Values values = compute.get();
            double[] series = values.series();
            m.put("value", series[WeeklySeries.WEEKS - 1]);
            m.put("previous", series[WeeklySeries.WEEKS - 2]);
            m.put("series", series);
            m.put("secondary", values.secondary());
            m.put("trackedSince", values.trackedSince());
            m.put("error", null);
        } catch (Exception e) {
            log.warn("[COCKPIT] Indicateur {} indisponible : {}", key, e.getMessage());
            m.put("error", "Indicateur indisponible");
        }
        return m;
    }

    // ── Calculs ─────────────────────────────────────────────────────────────

    private Values activeGarages(LocalDate today, LocalDateTime from, Set<UUID> excluded) {
        List<WeeklySeries.DayGarage> rows = new ArrayList<>();
        jdbc.query("SELECT activity_day, garage_id FROM staff_activity_days WHERE activity_day >= ?",
                rs -> { rows.add(new WeeklySeries.DayGarage(rs.getDate(1).toLocalDate(), rs.getObject(2, UUID.class))); },
                Date.valueOf(from.toLocalDate()));
        // Connexions et actions des membres d'atelier, pour l'historique d'avant le suivi quotidien.
        // Une action faite par l'admin en « voir en tant que » ne compte pas.
        jdbc.query("""
                SELECT DISTINCT CAST(a.created_at AS DATE), u.garage_id
                FROM audit_logs a JOIN users u ON u.id = a.user_id
                WHERE a.created_at >= ? AND u.garage_id IS NOT NULL
                  AND u.role IN ('GARAGE_OWNER', 'MECHANIC')
                  AND a.action NOT IN ('AUTH:LOGIN_FAILED', 'AUTH:MFA_FAILED')
                  AND (a.detail IS NULL OR a.detail NOT LIKE '%via l''admin %')
                """,
                rs -> { rows.add(new WeeklySeries.DayGarage(rs.getDate(1).toLocalDate(), rs.getObject(2, UUID.class))); },
                Timestamp.valueOf(from));
        return new Values(WeeklySeries.distinct(today, rows, excluded), null, null);
    }

    private Values workshopRequests(LocalDate today, LocalDateTime from) {
        Map<LocalDate, Long> perDay = new HashMap<>();
        jdbc.query("""
                SELECT CAST(created_at AS DATE), COUNT(*) FROM workshop_creation_requests
                WHERE created_at >= ? GROUP BY CAST(created_at AS DATE)
                """,
                rs -> { perDay.merge(rs.getDate(1).toLocalDate(), rs.getLong(2), Long::sum); },
                Timestamp.valueOf(from));
        return new Values(WeeklySeries.sum(today, perDay), null, null);
    }

    private Values startedGarages(LocalDate today, LocalDateTime from, Set<UUID> excluded) {
        Map<LocalDate, Long> perDay = new HashMap<>();
        jdbc.query("""
                SELECT garage_id, MIN(created_at) FROM (
                    SELECT garage_id, created_at FROM appointments
                    UNION ALL SELECT garage_id, created_at FROM quotes
                    UNION ALL SELECT garage_id, created_at FROM repair_orders
                    UNION ALL SELECT garage_id, created_at FROM invoices
                ) docs GROUP BY garage_id HAVING MIN(created_at) >= ?
                """,
                rs -> {
                    UUID garageId = rs.getObject(1, UUID.class);
                    if (garageId != null && !excluded.contains(garageId)) {
                        perDay.merge(rs.getTimestamp(2).toLocalDateTime().toLocalDate(), 1L, Long::sum);
                    }
                },
                Timestamp.valueOf(from));
        return new Values(WeeklySeries.sum(today, perDay), null, null);
    }

    private Values onlineBookings(LocalDate today, LocalDateTime from, Set<UUID> excluded) {
        Map<LocalDate, Long> perDay = new HashMap<>();
        jdbc.query("""
                SELECT CAST(created_at AS DATE), garage_id, COUNT(*) FROM appointments
                WHERE booked_online = TRUE AND created_at >= ?
                GROUP BY CAST(created_at AS DATE), garage_id
                """,
                rs -> {
                    if (!excluded.contains(rs.getObject(2, UUID.class))) {
                        perDay.merge(rs.getDate(1).toLocalDate(), rs.getLong(3), Long::sum);
                    }
                },
                Timestamp.valueOf(from));
        return new Values(WeeklySeries.sum(today, perDay), null, scope.trackedSince("082-admin-kpi-targets"));
    }

    private Values invoices(LocalDate today, Set<UUID> excluded) {
        Map<LocalDate, BigDecimal> amountPerDay = new HashMap<>();
        Map<LocalDate, Long> countPerDay = new HashMap<>();
        jdbc.query("""
                SELECT issue_date, garage_id, COUNT(*), COALESCE(SUM(total_ttc), 0) FROM invoices
                WHERE issue_date >= ? AND invoice_number IS NOT NULL
                  AND type = 'INVOICE' AND status <> 'DRAFT'
                GROUP BY issue_date, garage_id
                """,
                rs -> {
                    if (!excluded.contains(rs.getObject(2, UUID.class))) {
                        LocalDate day = rs.getDate(1).toLocalDate();
                        countPerDay.merge(day, rs.getLong(3), Long::sum);
                        amountPerDay.merge(day, rs.getBigDecimal(4), BigDecimal::add);
                    }
                },
                Date.valueOf(WeeklySeries.firstDay(today)));
        double[] counts = WeeklySeries.sum(today, countPerDay);
        long thisWeek = (long) counts[WeeklySeries.WEEKS - 1];
        String secondary = thisWeek == 1 ? "1 facture émise" : thisWeek + " factures émises";
        return new Values(WeeklySeries.sum(today, amountPerDay), secondary, null);
    }

    private Values serverErrors(LocalDate today, LocalDateTime from) {
        Map<LocalDate, Long> perDay = new HashMap<>();
        jdbc.query("""
                SELECT CAST(created_at AS DATE), COUNT(*) FROM server_errors
                WHERE created_at >= ? GROUP BY CAST(created_at AS DATE)
                """,
                rs -> { perDay.merge(rs.getDate(1).toLocalDate(), rs.getLong(2), Long::sum); },
                Timestamp.valueOf(from));
        return new Values(WeeklySeries.sum(today, perDay), null, scope.trackedSince("081-admin-cockpit-monitoring"));
    }
}
