package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.Vehicle;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Requêtes de liste : le nombre de requêtes SQL ne doit pas croître avec le nombre de lignes.
 *
 * <p>{@code findByGarageId} renvoyait ses agrégats sans rien précharger. Chaque ligne rendue à
 * l'écran réveillait ensuite ses associations paresseuses une par une — client, véhicule, lignes
 * du document — soit, pour une page de 20 devis, plus de cent allers-retours là où trois
 * suffisent. Le coût est invisible en démonstration, sur trois documents, et devient la lenteur
 * principale des écrans Devis et Factures d'un atelier en activité.
 *
 * <p>Les seuils sont volontairement exprimés en « nombre de requêtes indépendant du nombre de
 * documents » plutôt qu'en valeur exacte : c'est l'invariant qui compte.
 */
@JpaSliceTest
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class ListQueryFanOutTest {

    private static final int DOCUMENT_COUNT = 10;
    private static final int LINES_PER_DOCUMENT = 3;

    /**
     * Seuil constant, indépendant du nombre de documents : c'est l'invariant qui compte, pas la
     * valeur exacte. Mesures actuelles — liste complète : 1 requête ; page : 3 (la principale, le
     * comptage de pagination, et le lot de lignes). Avant correctif : 31 et 32.
     */
    private static final int MAX_QUERIES = 3;

    @Autowired private EntityManager em;
    @Autowired private QuoteRepository quoteRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private VehicleRepository vehicleRepository;

    private Garage garage;

    @BeforeEach
    void setUp() {
        garage = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));

        // Un client et un véhicule distincts par document : c'est la situation réelle d'une liste
        // d'atelier, et celle où l'éveil paresseux coûte le plus cher.
        for (int i = 1; i <= DOCUMENT_COUNT; i++) {
            Client client = em.merge(JpaTestFixtures.client(garage, "Client" + i, "Durand" + i));
            Vehicle vehicle = em.merge(JpaTestFixtures.vehicle(garage, client, String.format("AA-%03d-BB", i)));

            Quote quote = JpaTestFixtures.quote(garage, client, vehicle, String.format("DEV-20260907-%04d", i));
            for (int l = 0; l < LINES_PER_DOCUMENT; l++) {
                quote.getLines().add(JpaTestFixtures.quoteLine(quote, "Prestation " + l));
            }
            em.persist(quote);

            Invoice invoice = JpaTestFixtures.invoice(garage, client, String.format("FA-202609-%04d", i));
            for (int l = 0; l < LINES_PER_DOCUMENT; l++) {
                invoice.getLines().add(JpaTestFixtures.invoiceLine(invoice, "Prestation " + l));
            }
            em.persist(invoice);
        }
        em.flush();
    }

    @Test
    @DisplayName("Liste complète des devis : client, véhicule et lignes préchargés")
    void quoteListDoesNotFanOut() {
        long queries = countQueries(() -> {
            List<Quote> quotes = quoteRepository.findByGarageId(garage.getId());
            assertThat(quotes).hasSize(DOCUMENT_COUNT);
            quotes.forEach(this::renderQuote);
        });

        assertThat(queries).isLessThanOrEqualTo(MAX_QUERIES);
    }

    @Test
    @DisplayName("Page de devis : client, véhicule et lignes préchargés")
    void quotePageDoesNotFanOut() {
        long queries = countQueries(() -> {
            Page<Quote> quotes = quoteRepository.findByGarageId(garage.getId(), PageRequest.of(0, DOCUMENT_COUNT));
            assertThat(quotes.getContent()).hasSize(DOCUMENT_COUNT);
            quotes.getContent().forEach(this::renderQuote);
        });

        // Une requête de comptage s'ajoute pour la pagination.
        assertThat(queries).isLessThanOrEqualTo(MAX_QUERIES + 1);
    }

    @Test
    @DisplayName("Liste complète des factures : client et lignes préchargés")
    void invoiceListDoesNotFanOut() {
        long queries = countQueries(() -> {
            List<Invoice> invoices = invoiceRepository.findByGarageId(garage.getId());
            assertThat(invoices).hasSize(DOCUMENT_COUNT);
            invoices.forEach(this::renderInvoice);
        });

        assertThat(queries).isLessThanOrEqualTo(MAX_QUERIES);
    }

    @Test
    @DisplayName("Page de factures : client et lignes préchargés")
    void invoicePageDoesNotFanOut() {
        long queries = countQueries(() -> {
            Page<Invoice> invoices = invoiceRepository.findByGarageId(garage.getId(), PageRequest.of(0, DOCUMENT_COUNT));
            assertThat(invoices.getContent()).hasSize(DOCUMENT_COUNT);
            invoices.getContent().forEach(this::renderInvoice);
        });

        assertThat(queries).isLessThanOrEqualTo(MAX_QUERIES + 1);
    }

    @Test
    @DisplayName("Page de véhicules : le propriétaire de chaque ligne est préchargé")
    void vehiclePageDoesNotFanOut() {
        long queries = countQueries(() -> {
            Page<com.monpetitatelier.entity.Vehicle> vehicles =
                    vehicleRepository.findByGarageId(garage.getId(), PageRequest.of(0, DOCUMENT_COUNT));
            assertThat(vehicles.getContent()).hasSize(DOCUMENT_COUNT);
            vehicles.getContent().forEach(v -> {
                if (v.getClient() != null) v.getClient().getLastName();
            });
        });

        assertThat(queries).isLessThanOrEqualTo(MAX_QUERIES);
    }

    /** Ce que fait {@code QuoteController.mapToResponse} pour chaque ligne de la liste. */
    private void renderQuote(Quote quote) {
        if (quote.getClient() != null) quote.getClient().getLastName();
        if (quote.getVehicle() != null) quote.getVehicle().getDisplayLabel();
        assertThat(quote.getLines()).hasSize(LINES_PER_DOCUMENT);
    }

    /** Ce que fait {@code InvoiceController.mapToResponse} pour chaque ligne de la liste. */
    private void renderInvoice(Invoice invoice) {
        if (invoice.getClient() != null) invoice.getClient().getLastName();
        assertThat(invoice.getLines()).hasSize(LINES_PER_DOCUMENT);
    }

    private long countQueries(Runnable work) {
        em.flush();
        em.clear();
        Statistics statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        work.run();
        return statistics.getPrepareStatementCount();
    }
}
