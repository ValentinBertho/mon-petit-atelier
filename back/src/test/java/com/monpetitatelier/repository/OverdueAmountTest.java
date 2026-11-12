package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tuile « Factures impayées » du tableau de bord : même périmètre que la carte « À traiter
 * aujourd'hui ». Elle affichait 0 € pour une facture échue avec acompte (statut PARTIALLY_PAID).
 */
@JpaSliceTest
class OverdueAmountTest {

    @Autowired private EntityManager em;
    @Autowired private InvoiceRepository invoiceRepository;

    @Test
    @DisplayName("Reste à payer des factures échues, acompte déduit, avoirs et factures à venir exclus")
    void sumsRemainingOfPastDueInvoices() {
        LocalDate today = LocalDate.now();
        Garage garage = em.merge(JpaTestFixtures.garage("Garage des Tilleuls", "tilleuls"));
        Garage other = em.merge(JpaTestFixtures.garage("Auto Service Dupont", "dupont"));
        Client client = em.merge(JpaTestFixtures.client(garage, "Nathalie", "Caradec"));
        Client otherClient = em.merge(JpaTestFixtures.client(other, "Isabelle", "Garcia"));

        // Échue avec acompte de 50 € : reste 70 €
        save(garage, client, "FA-1", InvoiceStatus.PARTIALLY_PAID, today.minusDays(10), "50.00", InvoiceType.INVOICE);
        // Échue, pas encore passée en retard par le traitement quotidien : 120 €
        save(garage, client, "FA-2", InvoiceStatus.ISSUED, today.minusDays(1), null, InvoiceType.INVOICE);
        // Déjà en retard : 120 €
        save(garage, client, "FA-3", InvoiceStatus.OVERDUE, today.minusDays(40), null, InvoiceType.INVOICE);
        // Hors périmètre : pas encore échue, payée, avoir, autre atelier
        save(garage, client, "FA-4", InvoiceStatus.ISSUED, today.plusDays(5), null, InvoiceType.INVOICE);
        save(garage, client, "FA-5", InvoiceStatus.PAID, today.minusDays(10), "120.00", InvoiceType.INVOICE);
        save(garage, client, "AV-1", InvoiceStatus.ISSUED, today.minusDays(10), null, InvoiceType.CREDIT_NOTE);
        save(other, otherClient, "FA-6", InvoiceStatus.OVERDUE, today.minusDays(10), null, InvoiceType.INVOICE);
        em.flush();

        assertThat(invoiceRepository.sumOverdue(garage.getId(), today)).isEqualByComparingTo("310.00");
    }

    private void save(Garage garage, Client client, String number, InvoiceStatus status, LocalDate due,
                      String paid, InvoiceType type) {
        Invoice invoice = JpaTestFixtures.invoice(garage, client, number);
        invoice.setStatus(status);
        invoice.setDueDate(due);
        invoice.setType(type);
        invoice.setDepositAmount(paid != null ? new BigDecimal(paid) : null);
        em.persist(invoice);
    }
}
