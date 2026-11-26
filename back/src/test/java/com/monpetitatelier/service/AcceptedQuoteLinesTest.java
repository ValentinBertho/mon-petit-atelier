package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.RepairOrderLine;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Un devis complémentaire accepté rejoint l'OR. Avant, ses lignes n'y entraient jamais : les
 * travaux étaient faits et la facture tirée de l'OR ne les contenait pas.
 */
class AcceptedQuoteLinesTest {

    private RepairOrderRepository repairOrderRepository;
    private RepairOrderService service;
    private RepairOrder order;

    @BeforeEach
    void setUp() {
        repairOrderRepository = mock(RepairOrderRepository.class);
        when(repairOrderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service = new RepairOrderService(repairOrderRepository, mock(GarageRepository.class),
                mock(VehicleRepository.class), mock(AuditLogService.class));

        Garage garage = Garage.builder().name("Garage des Tilleuls").build();
        garage.setId(UUID.randomUUID());
        order = RepairOrder.builder().orderNumber("OR-1").status(RepairOrderStatus.IN_PROGRESS)
                .garage(garage).lines(new ArrayList<>(List.of(RepairOrderLine.builder()
                        .description("Révision").quantity(BigDecimal.ONE).unitPrice(new BigDecimal("200.00"))
                        .tvaRate(new BigDecimal("20")).totalHt(new BigDecimal("200.00"))
                        .totalTtc(new BigDecimal("240.00")).totalPrice(new BigDecimal("240.00"))
                        .lineType("LABOR").build())))
                .build();
        order.setId(UUID.randomUUID());
    }

    private Quote acceptedQuote(boolean complementary) {
        Quote quote = Quote.builder().quoteNumber("DEV-1").status(QuoteStatus.ACCEPTED)
                .repairOrder(order).complementary(complementary).build();
        quote.getLines().add(QuoteLine.builder().description("Plaquettes avant")
                .quantity(new BigDecimal("1")).unitPriceHt(new BigDecimal("58.00"))
                .tvaRate(new BigDecimal("20")).lineType("PART").quote(quote).build());
        quote.getLines().add(QuoteLine.builder().description("Main d'oeuvre freinage")
                .quantity(new BigDecimal("0.5")).unitPriceHt(new BigDecimal("60.00"))
                .tvaRate(new BigDecimal("20")).lineType("LABOR").quote(quote).build());
        return quote;
    }

    @Test
    void anAcceptedComplementaryQuoteIsAddedToTheOrder() {
        Quote quote = acceptedQuote(true);

        assertThat(service.addAcceptedQuoteLines(quote)).isTrue();

        assertThat(order.getLines()).extracting(RepairOrderLine::getDescription)
                .containsExactly("Révision", "Plaquettes avant", "Main d'oeuvre freinage");
        // 240 + 69,60 + 36 = 345,60 € TTC
        assertThat(order.getTotalAmount()).isEqualByComparingTo("345.60");
        assertThat(quote.getLinesAddedToOrderAt()).isNotNull();
    }

    @Test
    void theLinesAreAddedOnlyOnce() {
        Quote quote = acceptedQuote(true);
        service.addAcceptedQuoteLines(quote);

        assertThat(service.addAcceptedQuoteLines(quote)).isFalse();
        assertThat(order.getLines()).hasSize(3);
    }

    @Test
    void aQuoteMadeFromTheOrderLinesIsNotAddedAgain() {
        assertThat(service.addAcceptedQuoteLines(acceptedQuote(false))).isFalse();
        assertThat(order.getLines()).hasSize(1);
        verify(repairOrderRepository, never()).save(any());
    }

    @Test
    void anInvoicedOrderIsLeftUntouched() {
        order.setStatus(RepairOrderStatus.INVOICED);
        Quote quote = acceptedQuote(true);

        assertThat(service.addAcceptedQuoteLines(quote)).isFalse();
        assertThat(order.getLines()).hasSize(1);
        assertThat(quote.getLinesAddedToOrderAt()).isNull();
    }
}
