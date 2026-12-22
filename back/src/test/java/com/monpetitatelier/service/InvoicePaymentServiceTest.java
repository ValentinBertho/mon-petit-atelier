package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.PaymentMethod;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoicePaymentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import jakarta.persistence.EntityManager;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Facturation : encaissements et transitions de statut.
 *
 * <p>Ces parcours touchent à l'argent et à des obligations comptables : un règlement mal
 * enregistré fausse le récap caisse du gérant et l'export FEC remis au comptable.
 */
@ExtendWith(MockitoExtension.class)
class InvoicePaymentServiceTest {

    @Mock private InvoiceRepository invoiceRepository;
    @Mock private InvoicePaymentRepository invoicePaymentRepository;
    @Mock private GarageRepository garageRepository;

    @Mock private AuditLogService auditLogService;
    @Mock private com.monpetitatelier.service.cash.CashJournalService cashJournalService;

    @InjectMocks private InvoiceService invoiceService;

    private UUID garageId;
    private UUID invoiceId;
    private Invoice invoice;
    private List<InvoicePayment> ledger;

    @BeforeEach
    void setUp() {
        garageId = UUID.randomUUID();
        invoiceId = UUID.randomUUID();

        Garage garage = new Garage();
        garage.setId(garageId);
        garage.setSiret("44012345600011");
        garage.setMediatorName("Médiateur de la consommation AAA");

        invoice = new Invoice();
        invoice.setId(invoiceId);
        invoice.setGarage(garage);
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setTotalTtc(new BigDecimal("1000.00"));

        ledger = new ArrayList<>();

        lenient().when(invoiceRepository.findByIdAndGarageId(invoiceId, garageId))
                .thenReturn(Optional.of(invoice));
        lenient().when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateAscCreatedAtAsc(invoiceId))
                .thenAnswer(inv -> List.copyOf(ledger));
        lenient().when(invoicePaymentRepository.save(any(InvoicePayment.class)))
                .thenAnswer(inv -> {
                    InvoicePayment p = inv.getArgument(0);
                    ledger.add(p);
                    return p;
                });
    }

    @Test
    @DisplayName("Un acompte partiel laisse la facture en PARTIALLY_PAID et crée une ligne de règlement")
    void partialPaymentIsRecorded() {
        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("300.00"), "CB", null);

        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);
        assertThat(ledger).hasSize(1);
        assertThat(ledger.get(0).getAmount()).isEqualByComparingTo("300.00");
        assertThat(ledger.get(0).getPaymentMethod()).isEqualTo(PaymentMethod.CB);
    }

    @Test
    @DisplayName("Trois règlements successifs conservent chacun leur date et leur mode")
    void multiplePaymentsKeepTheirOwnDateAndMethod() {
        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("300.00"), "CB",
                LocalDate.now().minusDays(10));
        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("400.00"), "CHEQUE",
                LocalDate.now().minusDays(5));
        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("300.00"), "ESPECES", null);

        assertThat(ledger).hasSize(3);
        assertThat(ledger).extracting(InvoicePayment::getPaymentMethod)
                .containsExactly(PaymentMethod.CB, PaymentMethod.CHEQUE, PaymentMethod.ESPECES);
        assertThat(ledger).extracting(InvoicePayment::getPaymentDate).doesNotHaveDuplicates();
        // C'est le dernier versement qui solde la facture.
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    @DisplayName("Le cumul des règlements égal au TTC bascule la facture en PAID")
    void reachingTotalMarksInvoicePaid() {
        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("600.00"), "VIREMENT", null);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PARTIALLY_PAID);

        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("400.00"), "ESPECES", null);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
    }

    @Test
    @DisplayName("Un règlement qui dépasse le reste à payer est refusé")
    void overpaymentIsRejected() {
        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("900.00"), "CB", null);

        assertThatThrownBy(() ->
                invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("200.00"), "CB", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("dépasse le reste à payer");
        assertThat(ledger).hasSize(1);
    }

    @Test
    @DisplayName("Une date d'encaissement future est refusée")
    void futurePaymentDateIsRejected() {
        assertThatThrownBy(() -> invoiceService.applyDeposit(invoiceId, garageId,
                new BigDecimal("100.00"), "CB", LocalDate.now().plusDays(1)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("futur");
    }

    @Test
    @DisplayName("Aucun règlement ne peut être enregistré sur un brouillon")
    void draftInvoiceCannotReceivePayment() {
        invoice.setStatus(InvoiceStatus.DRAFT);

        assertThatThrownBy(() ->
                invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("100.00"), "CB", null))
                .isInstanceOf(BadRequestException.class);
        assertThat(ledger).isEmpty();
    }

    @Test
    @DisplayName("Solder une facture enregistre uniquement le reste à payer")
    void settleRecordsOnlyTheRemainder() {
        invoiceService.applyDeposit(invoiceId, garageId, new BigDecimal("700.00"), "VIREMENT", null);

        invoiceService.settleInvoice(invoiceId, garageId, "ESPECES", null);

        assertThat(ledger).hasSize(2);
        assertThat(ledger.get(1).getAmount()).isEqualByComparingTo("300.00");
        assertThat(ledger.get(1).getPaymentMethod()).isEqualTo(PaymentMethod.ESPECES);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoiceService.getTotalPaid(invoiceId)).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("Une facture émise ne peut pas être annulée par un simple changement de statut")
    void issuedInvoiceCannotBeCancelledByStatusChange() {
        assertThatThrownBy(() ->
                invoiceService.updateInvoiceStatus(invoiceId, garageId, InvoiceStatus.CANCELLED))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("avoir");
    }

    @Test
    @DisplayName("Une facture émise ne peut pas être rétrogradée en brouillon")
    void issuedInvoiceCannotGoBackToDraft() {
        assertThatThrownBy(() ->
                invoiceService.updateInvoiceStatus(invoiceId, garageId, InvoiceStatus.DRAFT))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Sans SIRET, la facture ne peut pas être finalisée")
    void siretIsRequiredToIssue() {
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.getGarage().setSiret(null);

        assertThatThrownBy(() -> invoiceService.issueInvoice(invoiceId, garageId))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("SIRET");
    }

    @Test
    @DisplayName("Sans médiateur de la consommation, la facture est quand même émise")
    void aMissingMediatorDoesNotBlockIssuing() {
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.getGarage().setMediatorName("  ");

        EntityManager entityManager = mock(EntityManager.class, RETURNS_DEEP_STUBS);
        when(entityManager.createNativeQuery(anyString()).setParameter(anyInt(), any())
                .setParameter(anyInt(), any()).setParameter(anyInt(), any()).getSingleResult()).thenReturn(1);
        ReflectionTestUtils.setField(invoiceService, "entityManager", entityManager);

        assertThat(invoiceService.issueInvoice(invoiceId, garageId).getStatus()).isEqualTo(InvoiceStatus.ISSUED);
    }
}
