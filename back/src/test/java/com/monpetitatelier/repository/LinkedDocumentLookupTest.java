package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un OR peut avoir plusieurs devis, et une facture annulée peut être refaite. Le second document
 * faisait échouer la lecture du lien, donc toute la liste des OR ou des devis de l'atelier.
 */
@JpaSliceTest
class LinkedDocumentLookupTest {

    @Autowired private EntityManager em;
    @Autowired private QuoteRepository quoteRepository;
    @Autowired private InvoiceRepository invoiceRepository;

    private Garage garage;
    private Client client;
    private Vehicle vehicle;
    private RepairOrder order;

    @BeforeEach
    void setUp() {
        garage = em.merge(JpaTestFixtures.garage("Garage des Tilleuls", "tilleuls"));
        client = em.merge(JpaTestFixtures.client(garage, "Camille", "Durand"));
        vehicle = em.merge(JpaTestFixtures.vehicle(garage, client, "AB-123-CD"));
        order = em.merge(JpaTestFixtures.repairOrder(garage, client, vehicle, "OR-1"));
    }

    @Test
    @DisplayName("Devis d'origine puis devis d'inspection : l'OR montre le dernier, la facture rappelle l'accepté")
    void severalQuotesOnOneOrder() {
        quote("DEV-1", QuoteStatus.ACCEPTED, 3);
        quote("DEV-2", QuoteStatus.SENT, 2);
        quote("DEV-3", QuoteStatus.CANCELLED, 1);

        assertThat(quoteRepository.findForRepairOrder(order.getId())).map(Quote::getQuoteNumber).contains("DEV-2");
        assertThat(quoteRepository.findForInvoicing(order.getId())).map(Quote::getQuoteNumber).contains("DEV-1");
    }

    @Test
    @DisplayName("Seulement des devis annulés : le plus récent reste lié")
    void onlyCancelledQuotes() {
        quote("DEV-1", QuoteStatus.CANCELLED, 2);
        quote("DEV-2", QuoteStatus.CANCELLED, 1);

        assertThat(quoteRepository.findForRepairOrder(order.getId())).map(Quote::getQuoteNumber).contains("DEV-2");
    }

    @Test
    @DisplayName("Facture annulée puis refaite : la facture valable l'emporte, même plus ancienne")
    void cancelledThenRedoneInvoice() {
        Quote quote = quote("DEV-1", QuoteStatus.ACCEPTED, 5);
        invoice("FA-1", InvoiceStatus.ISSUED, quote, 2);
        invoice("FA-2", InvoiceStatus.CANCELLED, quote, 1);

        assertThat(invoiceRepository.findForRepairOrder(order.getId())).map(Invoice::getInvoiceNumber).contains("FA-1");
        assertThat(invoiceRepository.findForQuote(quote.getId())).map(Invoice::getInvoiceNumber).contains("FA-1");
    }

    private Quote quote(String number, QuoteStatus status, int daysAgo) {
        Quote quote = JpaTestFixtures.quote(garage, client, vehicle, number);
        quote.setStatus(status);
        quote.setRepairOrder(order);
        em.persist(quote);
        em.flush();
        createdDaysAgo("quotes", quote.getId(), daysAgo);
        return quote;
    }

    private void invoice(String number, InvoiceStatus status, Quote quote, int daysAgo) {
        Invoice invoice = JpaTestFixtures.invoice(garage, client, number);
        invoice.setStatus(status);
        invoice.setQuote(quote);
        invoice.setRepairOrder(order);
        em.persist(invoice);
        em.flush();
        createdDaysAgo("invoices", invoice.getId(), daysAgo);
    }

    private void createdDaysAgo(String table, java.util.UUID id, int daysAgo) {
        em.createNativeQuery("UPDATE " + table + " SET created_at = ?1 WHERE id = ?2")
                .setParameter(1, LocalDateTime.now().minusDays(daysAgo)).setParameter(2, id).executeUpdate();
    }
}
