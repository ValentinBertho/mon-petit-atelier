package com.monpetitatelier.service;

import com.monpetitatelier.config.DataSeeder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Remise à zéro des seules données de démonstration.
 *
 * <p>Contrairement à un wipe complet, ce service ne supprime QUE les 3 garages de test
 * créés par le {@link DataSeeder} (et tout ce qui en dépend), puis ré-injecte un jeu de
 * test frais. Les garages réels (créés via une demande d'inscription) et leurs données
 * ne sont jamais touchés.
 *
 * <p>Accessible uniquement via l'endpoint /admin/reset-database (rôle ADMIN).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DatabaseResetService {

    private final JdbcTemplate jdbcTemplate;
    private final com.monpetitatelier.service.cash.CashJournalPurge cashJournalPurge;

    /**
     * Optionnel : le {@link DataSeeder} est annoté {@code @Profile("!prod")} et n'existe donc pas
     * en production. Un {@code ObjectProvider} évite de casser le démarrage du contexte prod, où
     * l'endpoint de reset est de toute façon désactivé.
     */
    private final ObjectProvider<DataSeeder> dataSeederProvider;

    /** Slugs des garages de démonstration créés par le DataSeeder. */
    public static final List<String> TEST_GARAGE_SLUGS = List.of(
            "garage-martin-fils", "auto-service-dupont", "atelier-du-cycle",
            com.monpetitatelier.config.ShowcaseGarageSeeder.SLUG,
            com.monpetitatelier.config.ShowcaseGarageSeeder.BIKE_SLUG);

    /** Emails des comptes (staff + clients) créés par le DataSeeder. */
    private static final List<String> TEST_USER_EMAILS = List.of(
            "admin@monpetitatelier.fr",
            "pierre.martin@monpetitatelier.fr",
            "lucas.bernard@monpetitatelier.fr",
            "francois.dupont@monpetitatelier.fr",
            "alexandre.roux@monpetitatelier.fr",
            "cycle@test.com",
            "meca-cycle@test.com",
            "admin@test.com",
            "meca@test.com",
            "marie.dupont@email.fr",
            "sophie.moreau@email.fr",
            "isabelle.garcia@email.fr",
            "fleet@monfort-logistique.fr",
            "demo@monpetitatelier.fr",
            "demo.meca@monpetitatelier.fr",
            "camille.durand@example.com",
            "demo.velo@monpetitatelier.fr",
            "demo.velo.meca@monpetitatelier.fr",
            "lea.martin@example.com");

    @Transactional
    public void resetAndReseed() {
        log.warn("=== RESET BDD : suppression des données de démonstration ===");

        List<UUID> garageIds = jdbcTemplate.queryForList(
                "SELECT id FROM garages WHERE slug IN (" + placeholders(TEST_GARAGE_SLUGS.size()) + ")",
                UUID.class, TEST_GARAGE_SLUGS.toArray());

        deleteTestData(garageIds);

        DataSeeder dataSeeder = dataSeederProvider.getIfAvailable();
        if (dataSeeder == null) {
            log.warn("=== RESET BDD : {} garage(s) de test supprimé(s). Pas de réinjection "
                    + "(DataSeeder indisponible sur ce profil) ===", garageIds.size());
            return;
        }

        log.warn("=== RESET BDD : {} garage(s) de test supprimé(s), réinjection des données ===", garageIds.size());
        dataSeeder.seedData();
    }

    private void deleteTestData(List<UUID> garageIds) {
        if (garageIds.isEmpty()) {
            // Les garages de test sont déjà absents : on nettoie seulement les comptes de seed
            // pour éviter un conflit d'unicité d'email lors de la réinjection.
            deleteTestUsers();
            return;
        }

        Object[] ids = garageIds.toArray();
        String in = placeholders(garageIds.size());
        garageIds.forEach(cashJournalPurge::deleteFictitiousJournal);

        // ── 1. Tables dépendantes scopées par garage ──────────────────────────
        deleteByGarage("notifications", ids, in);
        deleteByParentGarage("appointment_messages", "appointment_id", "appointments", ids, in);
        deleteByGarage("magic_links", ids, in);
        deleteByGarage("internal_notes", ids, in);
        deleteByGarage("automation_settings", ids, in);
        deleteByGarage("inspection_templates", ids, in);
        deleteByGarage("email_queue", ids, in);

        // ── 2. Séquences ───────────────────────────────────────────────────────
        deleteByGarage("invoice_sequences", ids, in);
        deleteByGarage("quote_sequences", ids, in);
        deleteByGarage("repair_order_sequences", ids, in);

        // ── 3. PV de réception (avant repair_orders / vehicles / clients) ──────
        jdbcTemplate.update("DELETE FROM vehicle_reception_items WHERE reception_id IN " +
                "(SELECT id FROM vehicle_receptions WHERE garage_id IN (" + in + "))", ids);
        deleteByGarage("vehicle_receptions", ids, in);

        // ── 4. Lignes de documents ─────────────────────────────────────────────
        deleteByParentGarage("invoice_lines", "invoice_id", "invoices", ids, in);
        // La FK porte ON DELETE CASCADE, mais on reste explicite comme pour les autres tables
        // filles : la RAZ ne doit pas dépendre d'un détail de schéma qui peut changer.
        deleteByParentGarage("invoice_payments", "invoice_id", "invoices", ids, in);
        deleteByParentGarage("quote_lines", "quote_id", "quotes", ids, in);
        deleteByParentGarage("repair_order_lines", "repair_order_id", "repair_orders", ids, in);
        deleteByParentGarage("repair_order_template_lines", "template_id", "repair_order_templates", ids, in);
        // Les liens catalogue d'inspection sont supprimés en cascade avec les items.
        jdbcTemplate.update("DELETE FROM inspection_report_items WHERE report_id IN " +
                "(SELECT id FROM inspection_reports WHERE repair_order_id IN " +
                "(SELECT id FROM repair_orders WHERE garage_id IN (" + in + ")))", ids);

        // ── 5. Documents (ordre imposé par les FK croisées) ────────────────────
        jdbcTemplate.update("UPDATE invoices SET credit_note_for_invoice_id = NULL WHERE garage_id IN (" + in + ")", ids);
        deleteByGarage("invoices", ids, in);
        jdbcTemplate.update("DELETE FROM inspection_reports WHERE repair_order_id IN " +
                "(SELECT id FROM repair_orders WHERE garage_id IN (" + in + "))", ids);
        deleteByGarage("quotes", ids, in);
        deleteByGarage("repair_orders", ids, in);

        // ── 6. Rendez-vous et réservations ─────────────────────────────────────
        deleteByGarage("appointments", ids, in);
        deleteByGarage("slot_reservations", ids, in);

        // ── 7. Planning garage ─────────────────────────────────────────────────
        deleteByGarage("closure_days", ids, in);
        deleteByGarage("availabilities", ids, in);

        // ── 8. Catalogue / services ────────────────────────────────────────────
        deleteByGarage("garage_services", ids, in);

        // ── 9. Véhicules ───────────────────────────────────────────────────────
        deleteByGarage("vehicles", ids, in);

        // ── 10. Templates OR ───────────────────────────────────────────────────
        deleteByGarage("repair_order_templates", ids, in);

        // ── 11. Modules ────────────────────────────────────────────────────────
        deleteByGarage("garage_modules", ids, in);

        // ── 12. Clients membres des garages de test ────────────────────────────
        List<UUID> clientIds = jdbcTemplate.queryForList(
                "SELECT DISTINCT client_id FROM client_garages WHERE garage_id IN (" + in + ")",
                UUID.class, ids);
        if (!clientIds.isEmpty()) {
            Object[] cids = clientIds.toArray();
            String cin = placeholders(clientIds.size());
            jdbcTemplate.update("DELETE FROM consent_history WHERE client_id IN (" + cin + ")", cids);
            jdbcTemplate.update("DELETE FROM magic_links WHERE client_id IN (" + cin + ")", cids);
            jdbcTemplate.update("DELETE FROM client_archived_garages WHERE client_id IN (" + cin + ")", cids);
            jdbcTemplate.update("DELETE FROM client_garages WHERE client_id IN (" + cin + ")", cids);
            jdbcTemplate.update("DELETE FROM clients WHERE id IN (" + cin + ")", cids);
        }

        // ── 13. Comptes de seed (avant les garages : users.garage_id) ──────────
        deleteTestUsers();

        // ── 14. Garages de test ────────────────────────────────────────────────
        jdbcTemplate.update("DELETE FROM garages WHERE id IN (" + in + ")", ids);
    }

    private void deleteTestUsers() {
        List<UUID> userIds = jdbcTemplate.queryForList(
                "SELECT id FROM users WHERE email IN (" + placeholders(TEST_USER_EMAILS.size()) + ")",
                UUID.class, TEST_USER_EMAILS.toArray());
        if (userIds.isEmpty()) return;

        Object[] uids = userIds.toArray();
        String uin = placeholders(userIds.size());
        jdbcTemplate.update("DELETE FROM verification_tokens WHERE user_id IN (" + uin + ")", uids);
        jdbcTemplate.update("DELETE FROM push_subscriptions WHERE user_id IN (" + uin + ")", uids);
        // Détache les références résiduelles éventuelles avant suppression.
        jdbcTemplate.update("UPDATE notifications SET user_id = NULL WHERE user_id IN (" + uin + ")", uids);
        jdbcTemplate.update("UPDATE appointment_messages SET user_id = NULL WHERE user_id IN (" + uin + ")", uids);
        jdbcTemplate.update("UPDATE internal_notes SET author_id = NULL WHERE author_id IN (" + uin + ")", uids);
        jdbcTemplate.update("UPDATE clients SET user_id = NULL WHERE user_id IN (" + uin + ")", uids);
        jdbcTemplate.update("DELETE FROM users WHERE id IN (" + uin + ")", uids);
    }

    private void deleteByGarage(String table, Object[] ids, String inClause) {
        int rows = jdbcTemplate.update("DELETE FROM " + table + " WHERE garage_id IN (" + inClause + ")", ids);
        log.debug("  DELETE FROM {} (garage) → {} lignes", table, rows);
    }

    private void deleteByParentGarage(String table, String fkColumn, String parentTable, Object[] ids, String inClause) {
        int rows = jdbcTemplate.update("DELETE FROM " + table + " WHERE " + fkColumn + " IN " +
                "(SELECT id FROM " + parentTable + " WHERE garage_id IN (" + inClause + "))", ids);
        log.debug("  DELETE FROM {} (via {}) → {} lignes", table, parentTable, rows);
    }

    private String placeholders(int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }
}
