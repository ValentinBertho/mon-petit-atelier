package com.monpetitatelier.repository;

import com.monpetitatelier.dto.response.VehicleHealthResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.service.VehicleHealthService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Le carnet de santé d'un véhicule ne se lit ni ne se modifie depuis un autre atelier. */
@JpaSliceTest
@Import(VehicleHealthService.class)
class VehicleHealthIsolationTest {

    @Autowired private EntityManager em;
    @Autowired private VehicleHealthService service;
    @MockBean private AuditLogService auditLogService;

    private Garage martin;
    private Garage dupont;
    private Vehicle vehicle;
    private InspectionReportItem brakes;

    @BeforeEach
    void setUp() {
        martin = em.merge(JpaTestFixtures.garage("Garage Martin & Fils", "garage-martin-fils"));
        dupont = em.merge(JpaTestFixtures.garage("Auto Service Dupont", "auto-service-dupont"));
        Client client = em.merge(JpaTestFixtures.client(martin, "Marie", "Durand"));
        vehicle = em.merge(JpaTestFixtures.vehicle(martin, client, "AA-123-BB"));
        RepairOrder ro = JpaTestFixtures.repairOrder(martin, client, vehicle, "OR-20260312-0001");
        ro.setMileageAtEntry(61_000);
        ro = em.merge(ro);

        InspectionReport report = InspectionReport.builder().repairOrder(ro).items(new ArrayList<>()).build();
        report.getItems().add(InspectionReportItem.builder().report(report)
                .category(InspectionItemCategory.BRAKES).label("Plaquettes avant")
                .status(InspectionItemStatus.ORANGE).notes("60 %").build());
        report.getItems().add(InspectionReportItem.builder().report(report)
                .category(InspectionItemCategory.LIGHTING).label("Feux de croisement")
                .status(InspectionItemStatus.GREEN).build());
        report = em.merge(report);
        em.flush();
        brakes = report.getItems().stream().filter(i -> i.getStatus() == InspectionItemStatus.ORANGE)
                .findFirst().orElseThrow();
    }

    @Test
    @DisplayName("L'atelier du véhicule voit le point à suivre et le kilométrage relevé")
    void theOwningGarageSeesOpenFindingsAndMileage() {
        VehicleHealthResponse health = service.getHealth(martin.getId(), vehicle.getId());

        assertThat(health.openFindings()).singleElement()
                .satisfies(f -> assertThat(f.label()).isEqualTo("Plaquettes avant"));
        assertThat(health.mileageHistory()).singleElement()
                .satisfies(r -> assertThat(r.mileage()).isEqualTo(61_000));
    }

    @Test
    @DisplayName("Un autre atelier ne lit pas le carnet et ne peut pas marquer un point traité")
    void anotherGarageCanNeitherReadNorResolve() {
        assertThatThrownBy(() -> service.getHealth(dupont.getId(), vehicle.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.resolveFinding(dupont.getId(), vehicle.getId(), brakes.getId(), null))
                .isInstanceOf(ResourceNotFoundException.class);

        em.clear();
        assertThat(em.find(InspectionReportItem.class, brakes.getId()).getResolvedAt()).isNull();
    }

    @Test
    @DisplayName("Un point marqué traité quitte le carnet")
    void aResolvedFindingLeavesTheRecord() {
        service.resolveFinding(martin.getId(), vehicle.getId(), brakes.getId(), "Remplacées par le client");
        em.flush();
        em.clear();

        assertThat(service.getHealth(martin.getId(), vehicle.getId()).openFindings()).isEmpty();
        assertThat(em.find(InspectionReportItem.class, brakes.getId()).getResolutionNote())
                .isEqualTo("Remplacées par le client");
    }
}
