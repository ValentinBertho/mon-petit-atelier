package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.InspectionReport;
import com.monpetitatelier.entity.InspectionReportItem;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.repository.GarageServiceRepository;
import com.monpetitatelier.repository.InspectionReportRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le devis tiré d'une inspection ne reprend que les points à réparer que l'atelier a laissés cochés. */
class InspectionQuoteTest {

    private final UUID garageId = UUID.randomUUID();
    private final UUID reportId = UUID.randomUUID();
    private InspectionReportRepository reports;
    private QuoteService quoteService;
    private InspectionReportService service;

    @BeforeEach
    void setUp() {
        reports = mock(InspectionReportRepository.class);
        quoteService = mock(QuoteService.class);
        when(quoteService.createQuote(any(), any())).thenAnswer(inv -> inv.getArgument(1));
        service = new InspectionReportService(reports, mock(RepairOrderRepository.class),
                mock(GarageServiceRepository.class), quoteService, mock(EmailService.class),
                mock(PdfGeneratorService.class));
    }

    @Test
    void unPointDecocheNEntrePasDansLeDevis() {
        givenReport(item("Plaquettes", InspectionItemStatus.RED, true),
                item("Pneus", InspectionItemStatus.ORANGE, true),
                item("Batterie", InspectionItemStatus.RED, false),
                item("Essuie-glaces", InspectionItemStatus.ORANGE, false));

        service.generateQuoteFromReport(garageId, reportId);

        assertThat(quotedDescriptions()).hasSize(2)
                .anyMatch(d -> d.contains("Plaquettes")).anyMatch(d -> d.contains("Pneus"));
    }

    @Test
    void unPointEnBonEtatResteCocheNEntrePasDansLeDevis() {
        givenReport(item("Plaquettes", InspectionItemStatus.RED, true),
                item("Pneus", InspectionItemStatus.GREEN, true));

        service.generateQuoteFromReport(garageId, reportId);

        assertThat(quotedDescriptions()).singleElement().asString().contains("Plaquettes");
    }

    @Test
    void aucunPointCocheNeCreePasDeDevisVide() {
        givenReport(item("Plaquettes", InspectionItemStatus.RED, false));

        assertThatThrownBy(() -> service.generateQuoteFromReport(garageId, reportId))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("Inclure dans le devis");
        verify(quoteService, never()).createQuote(any(), any());
    }

    private void givenReport(InspectionReportItem... items) {
        Garage garage = Garage.builder().name("Garage des Tilleuls").build();
        garage.setId(garageId);
        RepairOrder order = RepairOrder.builder().orderNumber("OR-1").garage(garage).build();
        InspectionReport report = InspectionReport.builder().repairOrder(order)
                .items(new ArrayList<>(List.of(items))).build();
        report.getItems().forEach(item -> item.setReport(report));
        when(reports.findById(reportId)).thenReturn(Optional.of(report));
    }

    private InspectionReportItem item(String label, InspectionItemStatus status, boolean includeInQuote) {
        return InspectionReportItem.builder().category(InspectionItemCategory.BRAKES).label(label)
                .status(status).includeInQuote(includeInQuote).catalogItemIds(new ArrayList<>()).build();
    }

    private List<String> quotedDescriptions() {
        ArgumentCaptor<Quote> quote = ArgumentCaptor.forClass(Quote.class);
        verify(quoteService).createQuote(eq(garageId), quote.capture());
        return quote.getValue().getLines().stream().map(QuoteLine::getDescription).toList();
    }
}
