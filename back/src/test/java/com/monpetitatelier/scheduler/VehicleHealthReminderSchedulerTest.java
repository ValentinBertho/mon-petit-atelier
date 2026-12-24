package com.monpetitatelier.scheduler;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.InspectionReportRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.service.AutomationSettingsService;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.ReminderDedupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Relance du carnet de santé : une fois, et seulement si le client n'est pas revenu. */
@ExtendWith(MockitoExtension.class)
class VehicleHealthReminderSchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 10);

    @Mock private InspectionReportRepository inspectionReportRepository;
    @Mock private RepairOrderRepository repairOrderRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private AutomationSettingsService automationSettingsService;
    @Mock private EmailService emailService;
    @Mock private ReminderDedupService reminderDedupService;
    @Mock private AppProperties appProperties;
    @InjectMocks private VehicleHealthReminderScheduler scheduler;

    private Garage garage;
    private Vehicle vehicle;
    private Client client;
    private RepairOrder inspectedOrder;
    private InspectionReport report;
    private AutomationSettings settings;

    @BeforeEach
    void setUp() {
        garage = Garage.builder().name("Garage Martin & Fils").slug("garage-martin-fils").build();
        garage.setId(UUID.randomUUID());
        client = Client.builder().firstName("Marie").lastName("Durand").email("marie@example.fr").build();
        client.setId(UUID.randomUUID());
        vehicle = Vehicle.builder().garage(garage).client(client).brand("Citroën").model("C3").build();
        vehicle.setId(UUID.randomUUID());
        inspectedOrder = RepairOrder.builder().garage(garage).vehicle(vehicle).orderNumber("OR-1").build();
        inspectedOrder.setId(UUID.randomUUID());
        inspectedOrder.setCreatedAt(TODAY.minusDays(60).atTime(9, 0));

        report = InspectionReport.builder().repairOrder(inspectedOrder).items(new ArrayList<>()).build();
        report.setId(UUID.randomUUID());
        report.setCreatedAt(TODAY.minusDays(60).atTime(10, 0));
        InspectionReportItem item = InspectionReportItem.builder().report(report)
                .category(InspectionItemCategory.BRAKES).label("Plaquettes avant")
                .status(InspectionItemStatus.ORANGE).notes("60 %").build();
        item.setId(UUID.randomUUID());
        report.getItems().add(item);

        settings = AutomationSettings.builder().healthReminderEnabled(true).build();
        lenient().when(inspectionReportRepository.findCreatedBetween(any(), any())).thenReturn(List.of(report));
        lenient().when(inspectionReportRepository.findForVehicleHealth(vehicle.getId(), garage.getId()))
                .thenReturn(List.of(report));
        lenient().when(automationSettingsService.getOrCreateForGarage(garage.getId())).thenReturn(settings);
        lenient().when(emailService.canEmailClient(client)).thenReturn(true);
        lenient().when(repairOrderRepository.findByVehicleIdAndGarageIdOrderByCreatedAtDesc(vehicle.getId(), garage.getId()))
                .thenReturn(List.of(inspectedOrder));
        lenient().when(reminderDedupService.tryReserve(anyString(), anyString(), any())).thenReturn(true);
        lenient().when(appProperties.getUrl()).thenReturn("https://app.example");
    }

    @Test
    @SuppressWarnings("unchecked")
    void remindsTheClientOfOpenPointsSixtyDaysAfterTheInspection() {
        assertThat(scheduler.sendVehicleHealthReminders(TODAY)).isEqualTo(1);

        ArgumentCaptor<List<String>> lines = ArgumentCaptor.forClass(List.class);
        verify(emailService).sendVehicleHealthReminderEmail(eq(garage.getId()), eq("marie@example.fr"), eq("Marie"),
                eq("Garage Martin & Fils"), anyString(), lines.capture(),
                eq("https://app.example/garage/garage-martin-fils"), any(), eq(false));
        assertThat(lines.getValue()).containsExactly(
                "Plaquettes avant — à surveiller, relevé le " + TODAY.minusDays(60).format(
                        java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " (60 %)");
        verify(reminderDedupService).tryReserve("HEALTH_" + report.getId(), "VEHICLE", vehicle.getId());
    }

    @Test
    void noReminderToTheNewOwnerForAnInspectionDoneBeforeThem() {
        Client previousOwner = Client.builder().firstName("Paul").build();
        previousOwner.setId(UUID.randomUUID());
        inspectedOrder.setClient(previousOwner);

        assertThat(scheduler.sendVehicleHealthReminders(TODAY)).isZero();
    }

    @Test
    void noReminderOnceTheClientCameBack() {
        RepairOrder newer = RepairOrder.builder().garage(garage).vehicle(vehicle).orderNumber("OR-2").build();
        newer.setId(UUID.randomUUID());
        newer.setCreatedAt(LocalDateTime.of(TODAY.minusDays(10), java.time.LocalTime.NOON));
        when(repairOrderRepository.findByVehicleIdAndGarageIdOrderByCreatedAtDesc(vehicle.getId(), garage.getId()))
                .thenReturn(List.of(newer, inspectedOrder));

        assertThat(scheduler.sendVehicleHealthReminders(TODAY)).isZero();
        verify(emailService, never()).sendVehicleHealthReminderEmail(any(), any(), any(), any(), any(), anyList(), any(), any(), anyBoolean());
    }

    @Test
    void noReminderForAnUnsubscribedClientOrWhenTheGarageTurnedItOff() {
        when(emailService.canEmailClient(client)).thenReturn(false);
        assertThat(scheduler.sendVehicleHealthReminders(TODAY)).isZero();

        lenient().when(emailService.canEmailClient(client)).thenReturn(true);
        settings.setHealthReminderEnabled(false);
        assertThat(scheduler.sendVehicleHealthReminders(TODAY)).isZero();
    }

    @Test
    void noReminderWhenEveryPointWasTreated() {
        report.getItems().get(0).setResolvedAt(TODAY.minusDays(5).atStartOfDay());

        assertThat(scheduler.sendVehicleHealthReminders(TODAY)).isZero();
        verify(reminderDedupService, never()).tryReserve(anyString(), anyString(), any());
    }
}
