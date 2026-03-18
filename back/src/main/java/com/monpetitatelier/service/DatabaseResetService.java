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

        // ── 1. Entités feuilles (références aux tables parentes) ──────────────
        deleteAll("notifications");
        deleteAll("audit_logs");
        deleteAll("verification_tokens");
        deleteAll("appointment_messages");

        // ── 2. Lignes de documents (cascade depuis les parents) ───────────────
        deleteAll("invoice_lines");
        deleteAll("invoices");
        deleteAll("quote_lines");
        deleteAll("quotes");
        deleteAll("repair_order_lines");
        deleteAll("inspection_report_items");
        deleteAll("inspection_reports");
        deleteAll("repair_orders");

        // ── 3. Rendez-vous et réservations ────────────────────────────────────
        deleteAll("appointments");
        deleteAll("slot_reservations");

        // ── 4. Planning garage ────────────────────────────────────────────────
        deleteAll("closure_days");
        deleteAll("availabilities");

        // ── 5. Catalogue / services ───────────────────────────────────────────
        deleteAll("workshop_catalog_items");
        deleteAll("garage_services");

        // ── 6. Véhicules ──────────────────────────────────────────────────────
        deleteAll("vehicles");

        // ── 7. Demandes atelier ───────────────────────────────────────────────
        deleteAll("workshop_creation_requests");

        // ── 8. Clients (cascade sur junction client_garages) ─────────────────
        deleteAll("client_garages");
        deleteAll("clients");

        // ── 9. Utilisateurs / Garages (dépendance circulaire) ─────────────────
        // Les utilisateurs ont une FK nullable vers les garages :
        // on coupe le lien avant de supprimer les garages, puis les users.
        jdbcTemplate.update("UPDATE users SET garage_id = NULL");
        deleteAll("garages");
        deleteAll("users");

        log.warn("=== RESET BDD : toutes les données supprimées ===");

        // ── 10. Ré-injection des données de test ──────────────────────────────
        dataSeeder.seedData();
    }

    private void deleteAll(String table) {
        int rows = jdbcTemplate.update("DELETE FROM " + table);
        log.debug("  DELETE FROM {} → {} lignes supprimées", table, rows);
    }
}
