package com.monpetitatelier.service;

import com.monpetitatelier.config.DataSeeder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service de remise à zéro complète de la base de données.
 * Supprime toutes les données dans le bon ordre FK puis re-joue le DataSeeder.
 *
 * Accessible uniquement via l'endpoint /admin/reset-database (rôle ADMIN).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DatabaseResetService {

    private final JdbcTemplate jdbcTemplate;
    private final DataSeeder dataSeeder;

    @Transactional
    public void resetAndReseed() {
        log.warn("=== RESET BDD : suppression de toutes les données ===");

        // ── 1. Tables feuilles sans dépendants ───────────────────────────────
        deleteAll("notifications");          // → users, garages
        deleteAll("audit_logs");             // standalone
        deleteAll("token_blacklist");        // standalone
        deleteAll("verification_tokens");    // → users
        deleteAll("reminder_history");       // standalone
        deleteAll("appointment_messages");   // → appointments, users
        deleteAll("magic_links");            // → clients, garages
        deleteAll("internal_notes");         // → garages, users
        deleteAll("automation_settings");    // → garages
        deleteAll("inspection_templates");   // → garages
        deleteAll("push_subscriptions");     // → users, garages
        deleteAll("email_queue");            // → garages
        deleteAll("consent_history");        // → clients

        // ── 2. Séquences ──────────────────────────────────────────────────────
        deleteAll("invoice_sequences");      // → garages
        deleteAll("quote_sequences");        // → garages
        deleteAll("repair_order_sequences"); // → garages

        // ── 3. Lignes de documents ────────────────────────────────────────────
        deleteAll("invoice_lines");                  // → invoices
        deleteAll("quote_lines");                    // → quotes
        deleteAll("repair_order_lines");             // → repair_orders
        deleteAll("repair_order_template_lines");    // → repair_order_templates
        deleteAll("inspection_item_catalog_links");  // → inspection_report_items, workshop_catalog_items
        deleteAll("inspection_report_items");        // → inspection_reports

        // ── 4. Documents (ordre imposé par les FK croisées) ───────────────────
        // invoices.credit_note_for_invoice_id est une FK auto-référentielle (avoir → facture).
        // ON DELETE SET NULL ne suffit pas pour un DELETE en masse : on coupe d'abord le lien.
        jdbcTemplate.update("UPDATE invoices SET credit_note_for_invoice_id = NULL");
        deleteAll("invoices");               // → repair_orders, quotes, clients, garages
        deleteAll("inspection_reports");     // → repair_orders
        deleteAll("quotes");                 // → repair_orders, appointments, clients, vehicles, garages
        deleteAll("repair_orders");          // → appointments, clients, vehicles, users, garages

        // ── 5. Rendez-vous et réservations ────────────────────────────────────
        deleteAll("appointments");           // → clients, vehicles, garage_services, users, garages
        deleteAll("slot_reservations");      // → garages

        // ── 6. Planning garage ────────────────────────────────────────────────
        deleteAll("closure_days");           // → garages
        deleteAll("availabilities");         // → garages

        // ── 7. Catalogue / services ───────────────────────────────────────────
        deleteAll("workshop_catalog_items"); // → garages
        deleteAll("garage_services");        // → garages

        // ── 8. Véhicules ──────────────────────────────────────────────────────
        deleteAll("vehicles");               // → clients, garages

        // ── 9. Templates OR ───────────────────────────────────────────────────
        deleteAll("repair_order_templates");  // → garages

        // ── 10. Demandes atelier ──────────────────────────────────────────────
        deleteAll("workshop_creation_requests"); // standalone / → garages

        // ── 11. Clients (junctions d'abord) ───────────────────────────────────
        deleteAll("client_archived_garages"); // → clients, garages
        deleteAll("client_garages");         // → clients, garages (CASCADE)
        deleteAll("clients");                // → users

        // ── 12. Utilisateurs / Garages (dépendance circulaire) ────────────────
        // users.garage_id est nullable : on coupe le lien avant de supprimer les garages.
        jdbcTemplate.update("UPDATE users SET garage_id = NULL");
        deleteAll("garages");
        deleteAll("users");

        log.warn("=== RESET BDD : toutes les données supprimées ===");

        // ── 13. Ré-injection des données de test ──────────────────────────────
        dataSeeder.seedData();
    }

    private void deleteAll(String table) {
        int rows = jdbcTemplate.update("DELETE FROM " + table);
        log.debug("  DELETE FROM {} → {} lignes supprimées", table, rows);
    }
}
