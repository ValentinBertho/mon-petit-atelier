package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.CashClosingResponse;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.PaymentMethod;
import com.monpetitatelier.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Récap caisse de fin de journée.
 *
 * <p>Le gérant compare ce total à son tiroir. Il doit refléter les sommes réellement encaissées ce
 * jour-là, et non le TTC des factures soldées : une facture de 1 000 € réglée 700 € par virement la
 * semaine précédente puis 300 € en espèces aujourd'hui doit peser 300 € en espèces, pas 1 000 €.
 */
@ExtendWith(MockitoExtension.class)
class CashClosingServiceTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private ClientRepository clientRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private RepairOrderRepository repairOrderRepository;
    @Mock private QuoteRepository quoteRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private InvoicePaymentRepository invoicePaymentRepository;

    @InjectMocks private DashboardService dashboardService;

    private InvoicePayment payment(String amount, PaymentMethod method) {
        Invoice invoice = new Invoice();
        invoice.setTotalTtc(new BigDecimal("1000.00"));
        return InvoicePayment.builder()
                .invoice(invoice)
                .amount(new BigDecimal(amount))
                .paymentDate(LocalDate.now())
                .paymentMethod(method)
                .build();
    }

    @Test
    @DisplayName("Seul le montant encaissé du jour est compté, pas le TTC de la facture")
    void onlyTodaysCashIsCounted() {
        UUID garageId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        when(invoicePaymentRepository.findCashInByGarageAndDate(garageId, today))
                .thenReturn(List.of(payment("300.00", PaymentMethod.ESPECES)));

        CashClosingResponse response = dashboardService.getCashClosing(garageId, today);

        assertThat(response.getTotal()).isEqualByComparingTo("300.00");
        assertThat(response.getByMethod()).hasSize(1);
        assertThat(response.getByMethod().get(0).getMethod()).isEqualTo("ESPECES");
        assertThat(response.getByMethod().get(0).getAmount()).isEqualByComparingTo("300.00");
    }

    @Test
    @DisplayName("Les encaissements sont regroupés par mode de règlement")
    void paymentsAreGroupedByMethod() {
        UUID garageId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        when(invoicePaymentRepository.findCashInByGarageAndDate(garageId, today))
                .thenReturn(List.of(
                        payment("100.00", PaymentMethod.CB),
                        payment("50.00", PaymentMethod.ESPECES),
                        payment("200.00", PaymentMethod.CB)));

        CashClosingResponse response = dashboardService.getCashClosing(garageId, today);

        assertThat(response.getTotal()).isEqualByComparingTo("350.00");
        assertThat(response.getCount()).isEqualTo(3);
        // Trié par montant décroissant : CB (300) devant espèces (50).
        assertThat(response.getByMethod().get(0).getMethod()).isEqualTo("CB");
        assertThat(response.getByMethod().get(0).getAmount()).isEqualByComparingTo("300.00");
        assertThat(response.getByMethod().get(0).getCount()).isEqualTo(2);
        assertThat(response.getByMethod().get(1).getAmount()).isEqualByComparingTo("50.00");
    }

    @Test
    @DisplayName("Un règlement au mode inconnu est rangé sous « Autre » plutôt que perdu")
    void unknownMethodFallsBackToOther() {
        UUID garageId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        when(invoicePaymentRepository.findCashInByGarageAndDate(garageId, today))
                .thenReturn(List.of(payment("75.00", null)));

        CashClosingResponse response = dashboardService.getCashClosing(garageId, today);

        assertThat(response.getTotal()).isEqualByComparingTo("75.00");
        assertThat(response.getByMethod().get(0).getMethod()).isEqualTo("AUTRE");
    }

    @Test
    @DisplayName("Journée sans encaissement : total à zéro, pas d'erreur")
    void emptyDayReturnsZero() {
        UUID garageId = UUID.randomUUID();
        LocalDate today = LocalDate.now();
        when(invoicePaymentRepository.findCashInByGarageAndDate(garageId, today))
                .thenReturn(List.of());

        CashClosingResponse response = dashboardService.getCashClosing(garageId, today);

        assertThat(response.getTotal()).isEqualByComparingTo("0");
        assertThat(response.getByMethod()).isEmpty();
        assertThat(response.getCount()).isZero();
    }
}
