package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.entity.enums.PaymentMethod;
import com.monpetitatelier.repository.InvoicePaymentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Export FEC (arrêté du 29 juillet 2013).
 *
 * <p>Le journal de banque doit refléter les encaissements réels : un acompte reçu en janvier et un
 * solde reçu en mars donnent deux écritures à leurs dates propres. L'ancienne implémentation
 * n'écrivait rien tant que la facture n'était pas intégralement payée, puis passait le TTC entier
 * à la date du dernier versement — un exercice comptable faux.
 */
@ExtendWith(MockitoExtension.class)
class FecExportServiceTest {

    @Mock private InvoiceRepository invoiceRepository;
    @Mock private InvoicePaymentRepository invoicePaymentRepository;

    @InjectMocks private FecExportService fecExportService;

    private Invoice issuedInvoice(String number, String ttc, LocalDate issueDate, InvoiceStatus status) {
        Client client = new Client();
        client.setId(UUID.randomUUID());
        client.setFirstName("Marie");
        client.setLastName("Dupont");

        Invoice invoice = new Invoice();
        invoice.setId(UUID.randomUUID());
        invoice.setInvoiceNumber(number);
        invoice.setType(InvoiceType.INVOICE);
        invoice.setStatus(status);
        invoice.setIssueDate(issueDate);
        invoice.setTotalTtc(new BigDecimal(ttc));
        invoice.setTotalHt(new BigDecimal(ttc));
        invoice.setTotalTva(BigDecimal.ZERO);
        invoice.setClient(client);
        return invoice;
    }

    private List<String> bankLines(String fec) {
        return Arrays.stream(fec.split("\n")).filter(l -> l.startsWith("BQ|")).toList();
    }

    @Test
    @DisplayName("Chaque règlement produit son écriture de banque, à sa date et son montant")
    void eachPaymentProducesItsOwnBankEntry() {
        UUID garageId = UUID.randomUUID();
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 12, 31);

        Invoice invoice = issuedInvoice("FA-202601-0001", "1000.00",
                LocalDate.of(2026, 1, 15), InvoiceStatus.PAID);

        when(invoiceRepository.findByGarageId(garageId)).thenReturn(List.of(invoice));
        when(invoicePaymentRepository.findByGarageAndPeriod(garageId, start, end)).thenReturn(List.of(
                InvoicePayment.builder().invoice(invoice).amount(new BigDecimal("700.00"))
                        .paymentDate(LocalDate.of(2026, 1, 20)).paymentMethod(PaymentMethod.VIREMENT).build(),
                InvoicePayment.builder().invoice(invoice).amount(new BigDecimal("300.00"))
                        .paymentDate(LocalDate.of(2026, 3, 10)).paymentMethod(PaymentMethod.ESPECES).build()));

        String fec = fecExportService.generateFec(garageId, start, end);
        List<String> bank = bankLines(fec);

        // Deux règlements × (banque + client) = 4 lignes.
        assertThat(bank).hasSize(4);
        assertThat(bank).anyMatch(l -> l.contains("20260120") && l.contains("700,00"));
        assertThat(bank).anyMatch(l -> l.contains("20260310") && l.contains("300,00"));
        // Le TTC entier ne doit jamais apparaître dans le journal de banque.
        assertThat(bank).noneMatch(l -> l.contains("1000,00"));
    }

    @Test
    @DisplayName("L'annulation d'un règlement ressort de la banque, elle ne s'y ajoute pas")
    void cancelledPaymentLeavesTheBank() {
        UUID garageId = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 1, 12);
        Invoice invoice = issuedInvoice("FA-202601-0003", "200.00", day, InvoiceStatus.ISSUED);
        InvoicePayment wrong = InvoicePayment.builder().invoice(invoice).amount(new BigDecimal("200.00"))
                .paymentDate(day).paymentMethod(PaymentMethod.CB).build();
        when(invoiceRepository.findByGarageId(garageId)).thenReturn(List.of(invoice));
        when(invoicePaymentRepository.findByGarageAndPeriod(garageId, day, day)).thenReturn(List.of(wrong,
                InvoicePayment.builder().invoice(invoice).amount(new BigDecimal("-200.00"))
                        .paymentDate(day).paymentMethod(PaymentMethod.CB).reversalOf(wrong).build()));

        List<String> bank = bankLines(fecExportService.generateFec(garageId, day, day));

        assertThat(bank).filteredOn(l -> l.contains("|512000|"))
                .satisfiesExactly(l -> assertThat(l).contains("|200,00|0,00|"),
                        l -> assertThat(l).contains("Annulation reglement FA-202601-0003", "|0,00|200,00|"));
    }

    @Test
    @DisplayName("Une facture partiellement payée a bien sa contrepartie bancaire")
    void partiallyPaidInvoiceStillHasBankEntry() {
        UUID garageId = UUID.randomUUID();
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);

        Invoice invoice = issuedInvoice("FA-202601-0002", "800.00",
                LocalDate.of(2026, 1, 5), InvoiceStatus.PARTIALLY_PAID);

        when(invoiceRepository.findByGarageId(garageId)).thenReturn(List.of(invoice));
        when(invoicePaymentRepository.findByGarageAndPeriod(garageId, start, end)).thenReturn(List.of(
                InvoicePayment.builder().invoice(invoice).amount(new BigDecimal("200.00"))
                        .paymentDate(LocalDate.of(2026, 1, 12)).paymentMethod(PaymentMethod.CB).build()));

        List<String> bank = bankLines(fecExportService.generateFec(garageId, start, end));

        assertThat(bank).hasSize(2);
        assertThat(bank).allMatch(l -> l.contains("200,00"));
    }

    @Test
    @DisplayName("L'en-tête FEC comporte les 18 colonnes réglementaires")
    void headerHasEighteenColumns() {
        UUID garageId = UUID.randomUUID();
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        when(invoiceRepository.findByGarageId(garageId)).thenReturn(List.of());
        when(invoicePaymentRepository.findByGarageAndPeriod(garageId, start, end)).thenReturn(List.of());

        String header = fecExportService.generateFec(garageId, start, end).split("\n")[0];

        assertThat(header.split("\\|")).hasSize(18);
        assertThat(header).startsWith("JournalCode|JournalLib|EcritureNum|EcritureDate");
    }
}
