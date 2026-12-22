package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.repository.QuoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Le prix du rendez-vous arrive dans le devis et l'OR. Avant : le nom de la prestation, à 0 €. */
class AppointmentPriceServiceTest {

    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final RepairOrderService repairOrderService = mock(RepairOrderService.class);
    private final AppointmentPriceService service = new AppointmentPriceService(quoteRepository, repairOrderService);

    private final UUID garageId = UUID.randomUUID();
    private final Garage garage = new Garage();
    private final GarageService diagnostic = GarageService.builder().name("Diagnostic").garage(garage).build();
    private final Appointment appointment = Appointment.builder().service(diagnostic).build();

    @BeforeEach
    void setUp() {
        appointment.setId(UUID.randomUUID());
        diagnostic.priceFromTtc(new BigDecimal("65.00"), new BigDecimal("20.00"));
        when(repairOrderService.createRepairOrder(eq(garageId), any())).thenAnswer(inv -> inv.getArgument(1));
        when(quoteRepository.findFirstByAppointmentIdOrderByCreatedAtDesc(any())).thenReturn(Optional.empty());
    }

    @Test
    void theRepairStartsWithThePriceOfTheAppointment() {
        RepairOrder order = service.openRepairOrder(garageId, RepairOrder.builder().build(), appointment);

        assertThat(order.getLines()).singleElement().satisfies(line -> {
            assertThat(line.getDescription()).isEqualTo("Diagnostic");
            assertThat(line.getUnitPrice()).isEqualByComparingTo("54.17");
            assertThat(line.getTotalTtc()).isEqualByComparingTo("65.00");
        });
    }

    @Test
    void theQuoteStartsWithThePriceOfTheAppointment() {
        Quote quote = Quote.builder().build();
        service.addServiceLine(quote, appointment);

        assertThat(quote.getLines()).singleElement().satisfies(line -> {
            assertThat(line.getQuote()).isSameAs(quote);
            assertThat(line.getTotalTtc()).isEqualByComparingTo("65.00");
        });
    }

    @Test
    void nothingIsAddedWithoutPriceOrWithoutAppointment() {
        diagnostic.priceFromTtc(null, new BigDecimal("20.00"));
        assertThat(service.openRepairOrder(garageId, RepairOrder.builder().build(), appointment).getLines()).isEmpty();
        assertThat(service.openRepairOrder(garageId, RepairOrder.builder().build(), null).getLines()).isEmpty();
    }

    @Test
    void aSignedQuoteWinsOverThePriceOfTheServiceAndIsLinked() {
        Quote signed = Quote.builder().status(QuoteStatus.ACCEPTED).build();
        signed.getLines().add(QuoteLine.builder().description("Freins avant").quantity(BigDecimal.ONE)
                .unitPriceHt(new BigDecimal("200.00")).tvaRate(new BigDecimal("20.00")).lineType("OTHER").build());
        when(quoteRepository.findFirstByAppointmentIdOrderByCreatedAtDesc(appointment.getId()))
                .thenReturn(Optional.of(signed));

        RepairOrder order = service.openRepairOrder(garageId, RepairOrder.builder().build(), appointment);

        assertThat(order.getLines()).singleElement()
                .satisfies(line -> assertThat(line.getTotalTtc()).isEqualByComparingTo("240.00"));
        assertThat(signed.getRepairOrder()).isSameAs(order);
    }

    @Test
    void aWorkshopWithoutVatChargesTheDisplayedPrice() {
        garage.setVatExempt(true);
        RepairOrder order = service.openRepairOrder(garageId, RepairOrder.builder().build(), appointment);

        assertThat(order.getLines()).singleElement().satisfies(line -> {
            assertThat(line.getUnitPrice()).isEqualByComparingTo("65.00");
            assertThat(line.getTotalTtc()).isEqualByComparingTo("65.00");
        });
    }
}
