package com.monpetitatelier.repository;

import com.monpetitatelier.dto.response.CashJournalResponse;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.entity.enums.PaymentMethod;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.InvoiceService;
import com.monpetitatelier.service.cash.CashArchive;
import com.monpetitatelier.service.cash.CashJournalService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Journal des encaissements : rien ne s'efface, une retouche se voit, l'archive se relit seule. */
@JpaSliceTest
@Import({CashJournalService.class, InvoiceService.class})
class CashJournalTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Autowired private EntityManager em;
    @Autowired private CashJournalService journal;
    @Autowired private InvoiceService invoices;
    @Autowired private CashRecordRepository records;
    @MockBean private AuditLogService auditLogService;

    private Garage garage;
    private Client client;

    @BeforeEach
    void setUp() {
        garage = em.merge(JpaTestFixtures.garage("Garage Martin", "garage-martin"));
        client = em.merge(JpaTestFixtures.client(garage, "Julie", "Robin"));
    }

    private Invoice invoice(String number, LocalDate issuedOn) {
        Invoice invoice = JpaTestFixtures.invoice(garage, client, number);
        invoice.setIssueDate(issuedOn);
        invoice.getLines().add(JpaTestFixtures.invoiceLine(invoice, "Vidange ; filtre \"Bosch\""));
        em.persist(invoice);
        em.flush();
        return invoice;
    }

    private Invoice pay(Invoice invoice, String amount, String method) {
        return invoices.applyDeposit(invoice.getId(), garage.getId(), new BigDecimal(amount), method, null);
    }

    private CashJournalResponse overview() {
        em.flush();
        em.clear();
        return journal.overview(garage.getId(), TODAY.withDayOfYear(1), TODAY);
    }

    private void tamper(String sql) {
        em.flush();
        assertThat(em.createNativeQuery(sql).executeUpdate()).isPositive();
    }

    @Test
    void openingTakesOverWhatExistedThenEachPaymentIsAddedOnce() {
        Invoice first = invoice("FA-1", TODAY);
        em.persist(InvoicePayment.builder().invoice(first).amount(new BigDecimal("50.00")).paymentDate(TODAY).build());

        pay(first, "70.00", "CB");
        CashJournalResponse overview = overview();

        assertThat(overview.getIssues()).isEmpty();
        assertThat(overview.getRecords()).isEqualTo(4);
        assertThat(overview.getModuleVersion()).isEqualTo(CashJournalService.MODULE_VERSION);
        assertThat(overview.getPeriod().salesTtc()).isEqualByComparingTo("120.00");
        assertThat(overview.getPeriod().collected()).isEqualByComparingTo("120.00");
        assertThat(overview.getPeriod().collectedByMethod()).containsOnlyKeys("CB", "INCONNU");
    }

    @Test
    void aCreditNoteReducesTheTurnover() {
        Invoice original = invoice("FA-1", TODAY);
        Invoice creditNote = JpaTestFixtures.invoice(garage, client, "AV-1");
        creditNote.setType(InvoiceType.CREDIT_NOTE);
        creditNote.setCreditNoteForInvoice(original);
        creditNote.setTotalHt(new BigDecimal("-100.00"));
        creditNote.setTotalTva(new BigDecimal("-20.00"));
        creditNote.setTotalTtc(new BigDecimal("-120.00"));
        em.persist(creditNote);

        assertThat(overview().getPeriod().salesTtc()).isZero();
        assertThat(overview().getPeriod().creditNotes()).isEqualTo(1);
    }

    @Test
    void aWrongPaymentIsCompensatedNeverErased() {
        Invoice invoice = invoice("FA-1", TODAY);
        pay(invoice, "120.00", "CB");
        UUID wrong = invoices.getPayments(invoice.getId()).get(0).getId();

        Invoice corrected = invoices.cancelPayment(invoice.getId(), wrong, garage.getId(), "Payé en espèces");

        assertThat(corrected.getStatus()).isEqualTo(InvoiceStatus.ISSUED);
        assertThat(corrected.getDepositAmount()).isNull();
        assertThat(corrected.getPaymentMethod()).isNull();
        pay(invoice, "120.00", "ESPECES");
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoices.getPayments(invoice.getId())).hasSize(3);

        CashJournalResponse overview = overview();
        assertThat(overview.getIssues()).isEmpty();
        assertThat(overview.getPeriod().reversals()).isEqualTo(1);
        assertThat(overview.getPeriod().collected()).isEqualByComparingTo("120.00");
        assertThat(overview.getPeriod().collectedByMethod().get("CB")).isZero();
    }

    @Test
    void cancellingOneOfTwoPaymentsKeepsTheOther() {
        Invoice invoice = invoice("FA-1", TODAY);
        invoice.setDueDate(TODAY.minusDays(1));
        pay(invoice, "50.00", "CHEQUE");
        pay(invoice, "70.00", "CB");
        UUID second = invoices.getPayments(invoice.getId()).stream()
                .filter(p -> p.getPaymentMethod() == PaymentMethod.CB).findFirst().orElseThrow().getId();

        Invoice corrected = invoices.cancelPayment(invoice.getId(), second, garage.getId(), "Mauvaise facture");

        assertThat(corrected.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
        assertThat(corrected.getDepositAmount()).isEqualByComparingTo("50.00");
        assertThat(corrected.getPaymentMethod()).isEqualTo(PaymentMethod.CHEQUE);
    }

    @Test
    void aPaymentIsCancelledOnceWithAReasonAndOnlyFromItsOwnInvoice() {
        Invoice invoice = invoice("FA-1", TODAY);
        Invoice other = invoice("FA-2", TODAY);
        pay(invoice, "120.00", "CB");
        UUID payment = invoices.getPayments(invoice.getId()).get(0).getId();

        assertThatThrownBy(() -> invoices.cancelPayment(invoice.getId(), payment, garage.getId(), " "))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> invoices.cancelPayment(other.getId(), payment, garage.getId(), "Erreur"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> invoices.cancelPayment(invoice.getId(), payment, UUID.randomUUID(), "Erreur"))
                .isInstanceOf(ResourceNotFoundException.class);
        invoices.cancelPayment(invoice.getId(), payment, garage.getId(), "Erreur");
        assertThatThrownBy(() -> invoices.cancelPayment(invoice.getId(), payment, garage.getId(), "Erreur"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void aPaymentNeedsItsMethod() {
        Invoice invoice = invoice("FA-1", TODAY);
        assertThatThrownBy(() -> pay(invoice, "120.00", null))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("mode de règlement");
    }

    @Test
    void aChangeMadeDirectlyInTheDatabaseIsReported() {
        Invoice invoice = invoice("FA-1", TODAY);
        pay(invoice, "120.00", "ESPECES");

        tamper("UPDATE invoice_payments SET amount = 20");
        assertThat(overview().getIssues()).singleElement().asString().contains("Règlement de 20.00 € sur FA-1", "différent");
        tamper("DELETE FROM invoice_payments");
        assertThat(overview().getIssues()).singleElement().asString().contains("120.00", "supprimé");
        tamper("UPDATE invoice_lines SET description = 'Autre'");
        assertThat(overview().getIssues()).anyMatch(issue -> issue.contains("Facture FA-1 différent"));
    }

    @Test
    void aRewrittenOrTruncatedJournalIsReported() {
        Invoice invoice = invoice("FA-1", TODAY);
        pay(invoice, "120.00", "ESPECES");

        tamper("UPDATE cash_records SET content = REPLACE(content, '120.00', '12.00') WHERE sequence_no = 3");
        assertThat(overview().getIssues()).anyMatch(issue -> issue.startsWith("Ligne 3 du journal modifiée"));
        tamper("DELETE FROM cash_records WHERE sequence_no = 3");
        assertThat(overview().getIssues()).contains("Des lignes manquent à la fin du journal.");
        tamper("DELETE FROM cash_records WHERE sequence_no = 2");
        pay(invoice("FA-2", TODAY), "10.00", "CB");
        assertThat(overview().getIssues()).contains("Ligne 2 absente du journal.");
    }

    @Test
    void theArchiveCanBeCheckedWithoutTheApplication() throws Exception {
        Invoice invoice = invoice("FA-1", TODAY);
        pay(invoice, "120.00", "VIREMENT");

        CashArchive archive = journal.archive(garage.getId(), TODAY.withDayOfYear(1), TODAY);

        Map<String, String> files = unzip(archive.content());
        assertThat(files).containsOnlyKeys("LISEZ-MOI.txt", "operations.csv", "lignes-de-facture.csv", "totaux.csv");
        assertThat(files.get("lignes-de-facture.csv")).contains("\"Vidange ; filtre \"\"Bosch\"\"\"");
        assertThat(files.get("totaux.csv")).contains("Total de la periode;1;0;100,00;20,00;120,00;1;0;120,00", "VIREMENT;120,00");
        assertThat(files.get("LISEZ-MOI.txt")).contains("Aucune anomalie").doesNotContain("Robin");
        assertThat(files.get("operations.csv")).doesNotContain("Robin");

        records.findByGarageIdOrderBySequenceNoAsc(garage.getId()).forEach(r -> assertThat(r.getHash())
                .isEqualTo(sha256((r.getSequenceNo() + "|" + r.getType() + "|" + r.getContent() + "|" + r.getPreviousHash())
                        .getBytes(StandardCharsets.UTF_8))));
        CashJournalResponse overview = overview();
        assertThat(overview.getIssues()).isEmpty();
        assertThat(overview.getArchives()).singleElement()
                .satisfies(a -> assertThat(a.sha256()).isEqualTo(sha256(archive.content())));
    }

    @Test
    void aYearIsArchivedOnceUnlessSomethingIsAddedAfterwards() {
        int year = TODAY.getYear() - 1;
        LocalDate lastDay = LocalDate.of(year, 12, 31);
        Invoice old = invoice("FA-1", lastDay);
        assertThat(journal.needsArchive(garage.getId(), year)).isFalse();
        journal.prepare(garage.getId());

        assertThat(journal.needsArchive(garage.getId(), year)).isTrue();
        journal.archive(garage.getId(), LocalDate.of(year, 2, 1), lastDay);
        assertThat(journal.needsArchive(garage.getId(), year)).isTrue();
        journal.archive(garage.getId(), LocalDate.of(year, 1, 1), lastDay);
        assertThat(journal.needsArchive(garage.getId(), year)).isFalse();

        invoices.applyDeposit(old.getId(), garage.getId(), BigDecimal.TEN, "CHEQUE", lastDay);
        assertThat(journal.needsArchive(garage.getId(), year)).isTrue();
    }

    @Test
    void eachWorkshopHasItsOwnJournal() {
        pay(invoice("FA-1", TODAY), "120.00", "CB");
        Garage other = em.merge(JpaTestFixtures.garage("Autre", "autre"));

        CashJournalResponse overview = journal.overview(other.getId(), TODAY, TODAY);

        assertThat(overview.getRecords()).isEqualTo(1);
        assertThat(overview.getPeriod().collected()).isZero();
        assertThat(overview().getIssues()).isEmpty();
    }

    private static Map<String, String> unzip(byte[] content) throws IOException {
        Map<String, String> files = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                files.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        return files;
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
