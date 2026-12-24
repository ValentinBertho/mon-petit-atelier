package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.VehicleHealthResponse.Finding;
import com.monpetitatelier.dto.response.VehicleHealthResponse.MileageReading;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.InspectionReport;
import com.monpetitatelier.entity.InspectionReportItem;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.monpetitatelier.entity.enums.InspectionItemStatus.GREEN;
import static com.monpetitatelier.entity.enums.InspectionItemStatus.ORANGE;
import static com.monpetitatelier.entity.enums.InspectionItemStatus.RED;
import static org.assertj.core.api.Assertions.assertThat;

/** Carnet de santé : quand un point reste ouvert, depuis quand, et lecture du kilométrage. */
class VehicleHealthServiceTest {

    private static final Client OWNER = client();

    private static Client client() {
        Client client = Client.builder().firstName("Julie").lastName("Robin").build();
        client.setId(UUID.randomUUID());
        return client;
    }

    private static InspectionReport report(String date, Object... labelAndStatus) {
        RepairOrder ro = RepairOrder.builder().client(OWNER).orderNumber("OR-" + date).build();
        ro.setId(UUID.randomUUID());
        InspectionReport report = InspectionReport.builder().repairOrder(ro).items(new ArrayList<>()).build();
        report.setId(UUID.randomUUID());
        report.setCreatedAt(LocalDate.parse(date).atTime(10, 0));
        for (int i = 0; i < labelAndStatus.length; i += 2) {
            InspectionReportItem item = InspectionReportItem.builder()
                    .report(report)
                    .category(InspectionItemCategory.BRAKES)
                    .label((String) labelAndStatus[i])
                    .status((InspectionItemStatus) labelAndStatus[i + 1])
                    .build();
            item.setId(UUID.randomUUID());
            report.getItems().add(item);
        }
        return report;
    }

    @Test
    void aPointSeenGreenAtTheNextInspectionIsClosed() {
        List<Finding> open = VehicleHealthService.openFindings(List.of(
                report("2026-03-12", "Plaquettes avant", ORANGE),
                report("2026-06-20", "Plaquettes avant", GREEN)));

        assertThat(open).isEmpty();
    }

    @Test
    void aPointStillFlaggedKeepsTheDateItWasFirstSeen() {
        List<Finding> open = VehicleHealthService.openFindings(List.of(
                report("2026-03-12", "Plaquettes avant", ORANGE),
                report("2026-06-20", "plaquettes avant ", RED)));

        assertThat(open).singleElement().satisfies(f -> {
            assertThat(f.status()).isEqualTo("RED");
            assertThat(f.since()).isEqualTo(LocalDate.parse("2026-03-12"));
            assertThat(f.lastSeen()).isEqualTo(LocalDate.parse("2026-06-20"));
            assertThat(f.repairOrderNumber()).isEqualTo("OR-2026-06-20");
        });
    }

    @Test
    void aPointMarkedTreatedIsClosedUntilAnInspectionFlagsItAgain() {
        InspectionReport march = report("2026-03-12", "Pneus arrière", ORANGE);
        march.getItems().get(0).setResolvedAt(LocalDateTime.parse("2026-04-01T09:00"));

        assertThat(VehicleHealthService.openFindings(List.of(march))).isEmpty();

        List<Finding> reopened = VehicleHealthService.openFindings(List.of(
                march, report("2026-09-01", "Pneus arrière", ORANGE)));
        assertThat(reopened).singleElement()
                .satisfies(f -> assertThat(f.since()).isEqualTo(LocalDate.parse("2026-09-01")));
    }

    @Test
    void urgentPointsComeFirst() {
        List<Finding> open = VehicleHealthService.openFindings(List.of(
                report("2026-03-12", "Balais d'essuie-glace", ORANGE, "Disques avant", RED, "Feux", GREEN)));

        assertThat(open).extracting(Finding::label).containsExactly("Disques avant", "Balais d'essuie-glace");
    }

    @Test
    void mileageIsSortedAndAReadingBelowAnEarlierOneIsFlagged() {
        List<MileageReading> readings = VehicleHealthService.withDecreasesFlagged(List.of(
                reading("2026-06-01", 64_000),
                reading("2025-06-01", 52_000),
                reading("2026-01-10", 61_000),
                reading("2026-01-10", 61_000),
                reading("2026-03-01", 6_100)));

        assertThat(readings).extracting(MileageReading::mileage).containsExactly(52_000, 61_000, 6_100, 64_000);
        assertThat(readings).extracting(MileageReading::lowerThanPrevious).containsExactly(false, false, true, false);
        assertThat(VehicleHealthService.estimateAnnualMileage(readings)).isEqualTo(12_000);
    }

    @Test
    void noAnnualEstimateOnLessThanThreeMonths() {
        assertThat(VehicleHealthService.estimateAnnualMileage(List.of(
                reading("2026-01-01", 10_000), reading("2026-02-01", 11_000)))).isNull();
    }

    private static MileageReading reading(String date, int km) {
        return new MileageReading(LocalDate.parse(date), km, "ENTRY", null, null, false);
    }

    @Test
    void theClientOnlySeesPointsFromReportsSentToThem() {
        InspectionReport sent = report("2026-03-12", "Plaquettes avant", ORANGE);
        sent.setSentAt(LocalDateTime.parse("2026-03-12T17:00"));
        InspectionReport notSent = report("2026-06-20", "Pneus arrière", RED);

        assertThat(VehicleHealthService.sharedWithClient(List.of(sent, notSent), Set.of(OWNER.getId())))
                .singleElement().satisfies(f -> assertThat(f.label()).isEqualTo("Plaquettes avant"));
    }

    @Test
    void aPointClosedByALaterInspectionDisappearsForTheClientEvenIfThatReportWasNotSent() {
        InspectionReport sent = report("2026-03-12", "Plaquettes avant", ORANGE);
        sent.setSentAt(LocalDateTime.parse("2026-03-12T17:00"));
        InspectionReport notSent = report("2026-06-20", "Plaquettes avant", GREEN);

        assertThat(VehicleHealthService.sharedWithClient(List.of(sent, notSent), Set.of(OWNER.getId()))).isEmpty();
    }

    @Test
    void theNewOwnerOfACarDoesNotSeeTheReportSentToThePreviousOne() {
        InspectionReport sent = report("2026-03-12", "Plaquettes avant", ORANGE);
        sent.setSentAt(LocalDateTime.parse("2026-03-12T17:00"));

        assertThat(VehicleHealthService.sharedWithClient(List.of(sent), Set.of(client().getId()))).isEmpty();
    }
}
