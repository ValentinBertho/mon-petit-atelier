package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.AttentionItemResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** « À traiter » : ce qui remonte, avec quelle urgence, et ce que le mécanicien ne voit pas. */
class AttentionServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);
    private static final Client CLIENT = Client.builder().firstName("Marie").lastName("Durand").build();

    private static RepairOrder order(RepairOrderStatus status, LocalDate lastChange) {
        RepairOrder order = RepairOrder.builder().orderNumber("OR-1").status(status).client(CLIENT).build();
        order.setId(UUID.randomUUID());
        order.setUpdatedAt(lastChange.atTime(9, 0));
        return order;
    }

    private static Quote sentQuote(LocalDate sentOn, LocalDate validUntil) {
        Quote quote = Quote.builder().quoteNumber("DEV-1").status(QuoteStatus.SENT).client(CLIENT)
                .totalTtc(new BigDecimal("480.00")).validUntil(validUntil).build();
        quote.setId(UUID.randomUUID());
        quote.setSentAt(sentOn.atTime(9, 0));
        return quote;
    }

    @Test
    void aPartPastItsExpectedDateIsUrgent() {
        RepairOrder order = order(RepairOrderStatus.WAITING_PARTS, TODAY.minusDays(6));
        order.setAwaitedPart("Alternateur");
        order.setPartSupplier("Autodistribution");
        order.setPartExpectedDate(TODAY.minusDays(2));

        AttentionItemResponse item = AttentionService.forRepairOrder(order, TODAY, false);

        assertThat(item.type()).isEqualTo("PART_LATE");
        assertThat(item.severity()).isEqualTo("HIGH");
        assertThat(item.detail()).contains("Alternateur", "Autodistribution", "OR-1", "Marie Durand");
    }

    @Test
    void aPartExpectedLaterIsNotReported() {
        RepairOrder order = order(RepairOrderStatus.WAITING_PARTS, TODAY.minusDays(6));
        order.setPartExpectedDate(TODAY.plusDays(2));

        assertThat(AttentionService.forRepairOrder(order, TODAY, true)).isNull();
    }

    @Test
    void waitingForPartsWithoutADateIsReportedAfterThreeDays() {
        assertThat(AttentionService.forRepairOrder(order(RepairOrderStatus.WAITING_PARTS, TODAY.minusDays(1)), TODAY, true))
                .isNull();
        assertThat(AttentionService.forRepairOrder(order(RepairOrderStatus.WAITING_PARTS, TODAY.minusDays(3)), TODAY, true)
                .type()).isEqualTo("PART_NO_DATE");
    }

    @Test
    void finishedWorkNotInvoicedIsForTheOwnerOnly() {
        RepairOrder done = order(RepairOrderStatus.COMPLETED, TODAY.minusDays(4));

        assertThat(AttentionService.forRepairOrder(done, TODAY, false)).isNull();
        AttentionItemResponse item = AttentionService.forRepairOrder(done, TODAY, true);
        assertThat(item.type()).isEqualTo("TO_INVOICE");
        assertThat(item.severity()).isEqualTo("HIGH");
        assertThat(AttentionService.forRepairOrder(order(RepairOrderStatus.COMPLETED, TODAY), TODAY, true)).isNull();
    }

    @Test
    void aQuoteAboutToExpireComesBeforeASleepingOne() {
        AttentionItemResponse expiring = AttentionService.forQuote(sentQuote(TODAY.minusDays(10), TODAY.plusDays(2)), TODAY, true);
        AttentionItemResponse sleeping = AttentionService.forQuote(sentQuote(TODAY.minusDays(6), TODAY.plusDays(20)), TODAY, true);

        assertThat(expiring.type()).isEqualTo("QUOTE_EXPIRING");
        assertThat(expiring.severity()).isEqualTo("HIGH");
        assertThat(sleeping.type()).isEqualTo("QUOTE_SLEEPING");
        assertThat(sleeping.severity()).isEqualTo("MEDIUM");
        assertThat(AttentionService.forQuote(sentQuote(TODAY.minusDays(2), TODAY.plusDays(20)), TODAY, true)).isNull();
    }

    @Test
    void theMechanicNeverSeesAnAmount() {
        Quote quote = sentQuote(TODAY.minusDays(6), TODAY.plusDays(20));

        assertThat(AttentionService.forQuote(quote, TODAY, true).detail()).contains("480,00 €");
        assertThat(AttentionService.forQuote(quote, TODAY, false).detail()).doesNotContain("480");
    }

    @Test
    void anOverdueInvoiceShowsWhatIsLeftToPay() {
        Invoice invoice = Invoice.builder().invoiceNumber("FAC-1").client(CLIENT)
                .totalTtc(new BigDecimal("1000.00")).depositAmount(new BigDecimal("300.00"))
                .dueDate(TODAY.minusDays(40)).build();
        invoice.setId(UUID.randomUUID());

        AttentionItemResponse item = AttentionService.forOverdueInvoice(invoice, TODAY);

        assertThat(item.severity()).isEqualTo("HIGH");
        assertThat(item.title()).contains("40 jours");
        assertThat(item.detail()).contains("reste 700,00 €");
    }

    @Test
    void urgentItemsComeFirstThenTheOldest() {
        AttentionItemResponse recentHigh = new AttentionItemResponse("A", "HIGH", "", "", "QUOTE", UUID.randomUUID(), TODAY);
        AttentionItemResponse oldMedium = new AttentionItemResponse("B", "MEDIUM", "", "", "QUOTE", UUID.randomUUID(), TODAY.minusDays(30));
        AttentionItemResponse oldHigh = new AttentionItemResponse("C", "HIGH", "", "", "QUOTE", UUID.randomUUID(), TODAY.minusDays(5));

        assertThat(AttentionService.sort(List.of(oldMedium, recentHigh, oldHigh)))
                .extracting(AttentionItemResponse::type).containsExactly("C", "A", "B");
    }

    @Test
    void aClientQuoteRequestBecomesUrgentAfterTwoDays() {
        Quote request = Quote.builder().quoteNumber("DEV-2").status(QuoteStatus.DRAFT).client(CLIENT)
                .requestedByClient(true).clientRequestMessage("Bruit au freinage à l'avant").build();
        request.setId(UUID.randomUUID());
        request.setCreatedAt(TODAY.minusDays(2).atTime(18, 0));

        AttentionItemResponse item = AttentionService.forQuoteRequest(request, TODAY);

        assertThat(item.type()).isEqualTo("QUOTE_REQUESTED");
        assertThat(item.severity()).isEqualTo("HIGH");
        assertThat(item.detail()).contains("Marie Durand", "Bruit au freinage");
    }

    @Test
    void anAcceptedQuoteOutsideItsOrderShowsNoAmountToTheMechanic() {
        Quote quote = Quote.builder().quoteNumber("DEV-3").status(QuoteStatus.ACCEPTED).client(CLIENT)
                .complementary(true).totalTtc(new BigDecimal("541.20")).build();
        quote.setId(UUID.randomUUID());

        assertThat(AttentionService.forAcceptedQuoteOutsideOrder(quote, TODAY, true).detail()).contains("541,20");
        AttentionItemResponse forMechanic = AttentionService.forAcceptedQuoteOutsideOrder(quote, TODAY, false);
        assertThat(forMechanic.severity()).isEqualTo("HIGH");
        assertThat(forMechanic.detail()).doesNotContain("€");
    }

    @Test
    void missingLegalInfoIsAnnouncedBeforeTheFirstInvoice() {
        Garage garage = Garage.builder().build();
        assertThat(AttentionService.forMissingLegalInfo(garage).severity()).isEqualTo("HIGH");
        assertThat(AttentionService.forMissingLegalInfo(garage).title()).contains("SIRET");

        garage.setSiret("12345678901234");
        AttentionItemResponse mediator = AttentionService.forMissingLegalInfo(garage);
        assertThat(mediator.severity()).isEqualTo("MEDIUM");
        assertThat(mediator.title()).contains("Médiateur");

        garage.setMediatorName("CM2C");
        assertThat(AttentionService.forMissingLegalInfo(garage)).isNull();
    }

    @Test
    void aQuoteToChaseCarriesTheClientPhone() {
        Quote quote = sentQuote(TODAY.minusDays(6), TODAY.plusDays(2));
        assertThat(AttentionService.forQuote(quote, TODAY, true).clientPhone()).isNull();

        quote.setClient(Client.builder().firstName("Marie").phone("06 39 98 00 11").build());
        assertThat(AttentionService.forQuote(quote, TODAY, true).clientPhone()).isEqualTo("06 39 98 00 11");
    }

    private static Appointment finished(LocalDate day) {
        Appointment appointment = Appointment.builder().status(AppointmentStatus.COMPLETED).client(CLIENT)
                .service(GarageService.builder().name("Climatisation").build())
                .startTime(day.atTime(14, 0)).endTime(day.atTime(15, 0)).build();
        appointment.setId(UUID.randomUUID());
        return appointment;
    }

    @Test
    void aFinishedAppointmentIsToBillFromTheNextDayAndUrgentAfterThree() {
        assertThat(AttentionService.forUnbilledAppointment(finished(TODAY), null, TODAY)).isNull();

        AttentionItemResponse item = AttentionService.forUnbilledAppointment(finished(TODAY.minusDays(1)), null, TODAY);
        assertThat(item.type()).isEqualTo("APPOINTMENT_TO_INVOICE");
        assertThat(item.severity()).isEqualTo("MEDIUM");
        assertThat(item.detail()).contains("Climatisation", "Marie Durand", "11/11");
        assertThat(AttentionService.forUnbilledAppointment(finished(TODAY.minusDays(3)), null, TODAY).severity())
                .isEqualTo("HIGH");
    }

    @Test
    void aDraftInvoiceIsOpenedRatherThanMadeAgain() {
        Invoice draft = Invoice.builder().build();
        draft.setId(UUID.randomUUID());

        AttentionItemResponse item = AttentionService.forUnbilledAppointment(finished(TODAY.minusDays(1)), draft, TODAY);

        assertThat(item.type()).isEqualTo("APPOINTMENT_INVOICE_DRAFT");
        assertThat(item.targetType()).isEqualTo("INVOICE");
        assertThat(item.targetId()).isEqualTo(draft.getId());
    }

    @Test
    void aSignedQuoteShowsItsAmountToTheOwnerOnly() {
        Quote quote = sentQuote(TODAY.minusDays(6), TODAY.plusDays(20));
        quote.setSignedAt(TODAY.minusDays(1).atTime(18, 0));

        AttentionItemResponse item = AttentionService.forAcceptedQuoteToStart(quote, TODAY, true);
        assertThat(item.severity()).isEqualTo("MEDIUM");
        assertThat(item.detail()).contains("480,00 €", "signé le 11/11");
        assertThat(AttentionService.forAcceptedQuoteToStart(quote, TODAY, false).detail()).doesNotContain("480");
        quote.setSignedAt(TODAY.minusDays(3).atTime(18, 0));
        assertThat(AttentionService.forAcceptedQuoteToStart(quote, TODAY, true).severity()).isEqualTo("HIGH");
    }

    @Test
    void aQuoteSignedAfterTheVisitIsWorkStillToStart() {
        Quote quote = sentQuote(TODAY.minusDays(6), TODAY.plusDays(20));
        quote.setAppointment(finished(TODAY.minusDays(4)));

        quote.setSignedAt(TODAY.minusDays(4).atTime(16, 0));
        assertThat(AttentionService.coveredByFinishedAppointment(quote)).isTrue();
        quote.setSignedAt(TODAY.minusDays(3).atTime(9, 0));
        assertThat(AttentionService.coveredByFinishedAppointment(quote)).isFalse();
    }
}
