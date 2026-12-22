package com.monpetitatelier.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Suppression forcée d'un garage et de toutes ses données associées.
 *
 * <p>Contrairement à {@code garageRepository.delete(...)} qui échoue dès qu'il existe des
 * données rattachées (contrainte d'intégrité), ce service supprime l'ensemble des
 * dépendances du garage dans le bon ordre FK, puis le garage lui-même.
 *
 * <p>Opération destructive et irréversible (inclut les factures, normalement conservées
 * pour raisons comptables) : à n'exposer qu'aux ADMIN, derrière une confirmation explicite.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GarageForceDeleteService {

    private final JdbcTemplate jdbcTemplate;
    private final com.monpetitatelier.service.cash.CashJournalService cashJournalService;
    private final com.monpetitatelier.service.cash.CashJournalPurge cashJournalPurge;

    /** Compte les principales données rattachées à un garage (aperçu avant suppression). */
    @Transactional(readOnly = true)
    public Map<String, Object> countAssociatedData(UUID garageId) {
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("clients", count("client_garages", garageId));
        counts.put("vehicles", count("vehicles", garageId));
        counts.put("appointments", count("appointments", garageId));
        counts.put("repairOrders", count("repair_orders", garageId));
        counts.put("quotes", count("quotes", garageId));
        counts.put("invoices", count("invoices", garageId));
        counts.put("services", count("garage_services", garageId));
        counts.put("staffUsers", count("users", garageId));
        return counts;
    }

    /**
     * Supprime le garage et toutes ses dépendances. Renvoie le décompte de ce qui a été supprimé.
     */
    @Transactional
    public Map<String, Object> forceDeleteGarage(UUID garageId) {
        Map<String, Object> summary = countAssociatedData(garageId);
        Object[] g = { garageId };

        // Le journal des encaissements d'un vrai atelier lui survit 6 ans (obligation fiscale) ;
        // celui d'un atelier d'essai ou de démonstration part avec lui.
        if (isFictitious(garageId)) {
            cashJournalPurge.deleteFictitiousJournal(garageId);
        } else {
            cashJournalService.prepare(garageId);
            cashJournalPurge.allowDeletion();
        }

        // ── Tables dépendantes scopées par garage ──
        jdbcTemplate.update("DELETE FROM notifications WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM appointment_messages WHERE appointment_id IN (SELECT id FROM appointments WHERE garage_id = ?)", g);
        jdbcTemplate.update("DELETE FROM magic_links WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM internal_notes WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM automation_settings WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM inspection_templates WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM email_queue WHERE garage_id = ?", g);

        jdbcTemplate.update("DELETE FROM invoice_sequences WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM quote_sequences WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM repair_order_sequences WHERE garage_id = ?", g);

        // PV de réception (avant repair_orders / vehicles / clients)
        jdbcTemplate.update("DELETE FROM vehicle_reception_items WHERE reception_id IN (SELECT id FROM vehicle_receptions WHERE garage_id = ?)", g);
        jdbcTemplate.update("DELETE FROM vehicle_receptions WHERE garage_id = ?", g);

        // Lignes de documents
        jdbcTemplate.update("DELETE FROM invoice_lines WHERE invoice_id IN (SELECT id FROM invoices WHERE garage_id = ?)", g);
        jdbcTemplate.update("DELETE FROM quote_lines WHERE quote_id IN (SELECT id FROM quotes WHERE garage_id = ?)", g);
        jdbcTemplate.update("DELETE FROM repair_order_lines WHERE repair_order_id IN (SELECT id FROM repair_orders WHERE garage_id = ?)", g);
        jdbcTemplate.update("DELETE FROM repair_order_template_lines WHERE template_id IN (SELECT id FROM repair_order_templates WHERE garage_id = ?)", g);
        jdbcTemplate.update("DELETE FROM inspection_report_items WHERE report_id IN (SELECT id FROM inspection_reports WHERE repair_order_id IN (SELECT id FROM repair_orders WHERE garage_id = ?))", g);

        // Documents (ordre imposé par les FK croisées)
        jdbcTemplate.update("UPDATE invoices SET credit_note_for_invoice_id = NULL WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM invoices WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM inspection_reports WHERE repair_order_id IN (SELECT id FROM repair_orders WHERE garage_id = ?)", g);
        jdbcTemplate.update("DELETE FROM quotes WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM repair_orders WHERE garage_id = ?", g);

        // RDV / réservations / planning / catalogue / véhicules / templates / modules
        jdbcTemplate.update("DELETE FROM appointments WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM slot_reservations WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM closure_days WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM availabilities WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM garage_services WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM vehicles WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM repair_order_templates WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM garage_modules WHERE garage_id = ?", g);

        // ── Clients rattachés à ce garage ──
        // On retire l'appartenance à ce garage ; les clients qui n'ont plus aucun garage
        // sont supprimés (les clients partagés avec un autre garage sont conservés).
        List<UUID> clientIds = jdbcTemplate.queryForList(
                "SELECT client_id FROM client_garages WHERE garage_id = ?", UUID.class, garageId);
        jdbcTemplate.update("DELETE FROM client_archived_garages WHERE garage_id = ?", g);
        jdbcTemplate.update("DELETE FROM client_garages WHERE garage_id = ?", g);
        for (UUID clientId : clientIds) {
            Integer remaining = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM client_garages WHERE client_id = ?", Integer.class, clientId);
            if (remaining != null && remaining == 0) {
                deleteOrphanClient(clientId);
            }
        }

        // ── Comptes staff (propriétaire, mécaniciens) rattachés au garage ──
        List<UUID> userIds = jdbcTemplate.queryForList(
                "SELECT id FROM users WHERE garage_id = ?", UUID.class, garageId);
        for (UUID userId : userIds) {
            deleteUser(userId);
        }

        // ── Garage ──
        jdbcTemplate.update("DELETE FROM garages WHERE id = ?", g);

        log.warn("[GARAGE] Suppression forcée terminée pour {} → {}", garageId, summary);
        return summary;
    }

    private boolean isFictitious(UUID garageId) {
        return jdbcTemplate.query("SELECT demo, slug FROM garages WHERE id = ?",
                (rs, i) -> rs.getBoolean("demo") || DatabaseResetService.TEST_GARAGE_SLUGS.contains(rs.getString("slug")),
                garageId).stream().anyMatch(Boolean::booleanValue);
    }

    private void deleteOrphanClient(UUID clientId) {
        List<UUID> linkedUsers = jdbcTemplate.queryForList(
                "SELECT user_id FROM clients WHERE id = ? AND user_id IS NOT NULL", UUID.class, clientId);
        Object[] c = { clientId };
        jdbcTemplate.update("DELETE FROM consent_history WHERE client_id = ?", c);
        jdbcTemplate.update("DELETE FROM magic_links WHERE client_id = ?", c);
        jdbcTemplate.update("DELETE FROM client_archived_garages WHERE client_id = ?", c);
        jdbcTemplate.update("DELETE FROM clients WHERE id = ?", c);
        // Supprime le compte CLIENT associé s'il n'est plus rattaché à aucun client.
        for (UUID userId : linkedUsers) {
            Integer stillRef = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM clients WHERE user_id = ?", Integer.class, userId);
            String role = jdbcTemplate.queryForObject(
                    "SELECT role FROM users WHERE id = ?", String.class, userId);
            if (stillRef != null && stillRef == 0 && "CLIENT".equals(role)) {
                deleteUser(userId);
            }
        }
    }

    private void deleteUser(UUID userId) {
        Object[] u = { userId };
        jdbcTemplate.update("DELETE FROM verification_tokens WHERE user_id = ?", u);
        jdbcTemplate.update("DELETE FROM push_subscriptions WHERE user_id = ?", u);
        jdbcTemplate.update("UPDATE notifications SET user_id = NULL WHERE user_id = ?", u);
        jdbcTemplate.update("UPDATE appointment_messages SET user_id = NULL WHERE user_id = ?", u);
        jdbcTemplate.update("UPDATE internal_notes SET author_id = NULL WHERE author_id = ?", u);
        jdbcTemplate.update("UPDATE clients SET user_id = NULL WHERE user_id = ?", u);
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", u);
    }

    private long count(String table, UUID garageId) {
        Long n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE garage_id = ?", Long.class, garageId);
        return n != null ? n : 0L;
    }
}
