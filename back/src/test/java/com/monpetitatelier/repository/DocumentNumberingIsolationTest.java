package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Numérotation des devis, OR et factures : unique <em>par garage</em>, pas globalement.
 *
 * <p>Régression de la migration 058. Les séquences sont scopées {@code (garage_id, date_key)} et
 * repartent à 1 chaque jour pour chaque atelier : deux garages créant leur premier devis le même
 * jour obtiennent tous les deux {@code DEV-YYYYMMDD-0001}. Tant que les tables portaient la
 * contrainte UNIQUE <em>globale</em> posée en migration 001, le second partait en 409 — le bug
 * apparaissait dès le deuxième garage en production. Le cas était corrigé pour les factures
 * (migration 044) sans avoir été étendu aux devis ni aux OR.
 *
 * <p>Le schéma de cette tranche vient du mapping Hibernate : les index uniques que les migrations
 * 044 et 058 posent y sont recréés à l'identique, et le test vérifie d'abord qu'Hibernate ne
 * génère de son côté aucune contrainte unique globale sur ces colonnes — c'est cette déclaration
 * de mapping, retirée en v0.53, qui décrivait la contrainte fautive.
 */
@JpaSliceTest
class DocumentNumberingIsolationTest {

    /** Index posés par les migrations 044 (factures) et 058 (devis, OR). */
    private static final List<String> PER_GARAGE_UNIQUE_INDEXES = List.of(
            "CREATE UNIQUE INDEX quotes_quote_number_garage_uniq ON quotes (quote_number, garage_id)",
            "CREATE UNIQUE INDEX repair_orders_order_number_garage_uniq ON repair_orders (order_number, garage_id)",
            "CREATE UNIQUE INDEX invoices_invoice_number_garage_uniq ON invoices (invoice_number, garage_id)");

    @Autowired private EntityManager em;
    @Autowired private DataSource dataSource;

    private Garage martin;
    private Garage dupont;
    private Client clientMartin;
    private Client clientDupont;
    private Vehicle vehiculeMartin;
    private Vehicle vehiculeDupont;

    @BeforeEach
    void setUp() {
        PER_GARAGE_UNIQUE_INDEXES.forEach(sql ->
                em.createNativeQuery("CREATE UNIQUE INDEX IF NOT EXISTS "
                        + sql.substring("CREATE UNIQUE INDEX ".length())).executeUpdate());

        martin = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        dupont = em.merge(JpaTestFixtures.garage("Auto Service Dupont", "auto-service-dupont"));

        clientMartin = em.merge(JpaTestFixtures.client(martin, "Marie", "Durand"));
        clientDupont = em.merge(JpaTestFixtures.client(dupont, "Paul", "Lefevre"));

        vehiculeMartin = em.merge(JpaTestFixtures.vehicle(martin, clientMartin, "AA-123-BB"));
        vehiculeDupont = em.merge(JpaTestFixtures.vehicle(dupont, clientDupont, "CC-456-DD"));
        em.flush();
    }

    @Test
    @DisplayName("Aucune contrainte unique globale sur les numéros de document")
    void mappingDeclaresNoGlobalUniqueConstraint() throws SQLException {
        assertThat(globalUniqueIndexesOn("quotes", "quote_number")).isEmpty();
        assertThat(globalUniqueIndexesOn("repair_orders", "order_number")).isEmpty();
        assertThat(globalUniqueIndexesOn("invoices", "invoice_number")).isEmpty();
    }

    @Nested
    @DisplayName("Deux garages, même jour, même numéro")
    class AcrossGarages {

        @Test
        @DisplayName("Devis — DEV-20260907-0001 pour chacun des deux ateliers")
        void quotesDoNotCollide() {
            em.persist(JpaTestFixtures.quote(martin, clientMartin, vehiculeMartin, "DEV-20260907-0001"));

            assertThatCode(() -> {
                em.persist(JpaTestFixtures.quote(dupont, clientDupont, vehiculeDupont, "DEV-20260907-0001"));
                em.flush();
            }).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("OR — OR-20260907-0001 pour chacun des deux ateliers")
        void repairOrdersDoNotCollide() {
            em.persist(JpaTestFixtures.repairOrder(martin, clientMartin, vehiculeMartin, "OR-20260907-0001"));

            assertThatCode(() -> {
                em.persist(JpaTestFixtures.repairOrder(dupont, clientDupont, vehiculeDupont, "OR-20260907-0001"));
                em.flush();
            }).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Facture — FA-202609-0001 pour chacun des deux ateliers")
        void invoicesDoNotCollide() {
            em.persist(JpaTestFixtures.invoice(martin, clientMartin, "FA-202609-0001"));

            assertThatCode(() -> {
                em.persist(JpaTestFixtures.invoice(dupont, clientDupont, "FA-202609-0001"));
                em.flush();
            }).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Un même garage ne peut pas réutiliser un numéro")
    class WithinAGarage {

        @Test
        @DisplayName("Devis")
        void quoteNumbersStayUniquePerGarage() {
            em.persist(JpaTestFixtures.quote(martin, clientMartin, vehiculeMartin, "DEV-20260907-0001"));
            em.persist(JpaTestFixtures.quote(martin, clientMartin, vehiculeMartin, "DEV-20260907-0001"));

            assertThatThrownBy(em::flush).isInstanceOf(PersistenceException.class);
        }

        @Test
        @DisplayName("OR")
        void orderNumbersStayUniquePerGarage() {
            em.persist(JpaTestFixtures.repairOrder(martin, clientMartin, vehiculeMartin, "OR-20260907-0001"));
            em.persist(JpaTestFixtures.repairOrder(martin, clientMartin, vehiculeMartin, "OR-20260907-0001"));

            assertThatThrownBy(em::flush).isInstanceOf(PersistenceException.class);
        }

        @Test
        @DisplayName("Facture")
        void invoiceNumbersStayUniquePerGarage() {
            em.persist(JpaTestFixtures.invoice(martin, clientMartin, "FA-202609-0001"));
            em.persist(JpaTestFixtures.invoice(martin, clientMartin, "FA-202609-0001"));

            assertThatThrownBy(em::flush).isInstanceOf(PersistenceException.class);
        }
    }

    /**
     * Index uniques portant sur la <em>seule</em> colonne de numéro — c'est-à-dire une unicité
     * globale. Les index par garage posés en {@link #setUp()} en portent deux et sont donc exclus.
     */
    private List<String> globalUniqueIndexesOn(String table, String column) throws SQLException {
        Map<String, List<String>> columnsByIndex = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection();
             ResultSet rs = connection.getMetaData().getIndexInfo(null, null, table, true, false)) {
            while (rs.next()) {
                String index = rs.getString("INDEX_NAME");
                String indexedColumn = rs.getString("COLUMN_NAME");
                if (index == null || indexedColumn == null) continue;
                columnsByIndex.computeIfAbsent(index, k -> new ArrayList<>())
                        .add(indexedColumn.toLowerCase(Locale.ROOT));
            }
        }
        return columnsByIndex.entrySet().stream()
                .filter(entry -> entry.getValue().equals(List.of(column)))
                .map(Map.Entry::getKey)
                .toList();
    }
}
