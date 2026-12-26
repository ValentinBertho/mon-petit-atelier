package com.monpetitatelier.scheduler;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.AutomationSettings;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Rappels d'échéance CT et révision.
 *
 * <p>Deux régressions couvertes ici :
 *
 * <ul>
 *   <li>La sélection se faisait en <em>égalité stricte</em> sur « échéance = aujourd'hui + préavis ».
 *       Un véhicule dont l'échéance était saisie à moins de jours que le préavis configuré — le cas
 *       courant quand on la renseigne à la clôture d'un OR — n'était jamais rencontré et ne recevait
 *       aucun rappel. Le garage croyait l'automatisation active.</li>
 *   <li>Ces envois appelaient {@code EmailService} en direct, sans passer par
 *       {@code canEmailClient()} : un client désinscrit continuait de recevoir des rappels.</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class DueDateReminderSchedulerTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private QuoteRepository quoteRepository;
    @Mock private InvoiceRepository invoiceRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private GarageRepository garageRepository;
    @Mock private UserRepository userRepository;
    @Mock private AutomationSettingsService automationSettingsService;
    @Mock private NotificationTriggerService notificationTriggerService;
    @Mock private EmailService emailService;
    @Mock private SmsService smsService;
    @Mock private MagicLinkService magicLinkService;
    @Mock private ReminderDedupService reminderDedupService;
    @Mock private AppProperties appProperties;
    @Mock private EmailQueueRepository emailQueueRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private SlotReservationService slotReservationService;
    @Mock private ClientRepository clientRepository;
    @Mock private GdprService gdprService;
    @Mock private com.monpetitatelier.service.admin.ServerErrorRecorder serverErrorRecorder;
    // Les relances tournent chacune dans une transaction : un gestionnaire simulé suffit ici.
    @Mock private org.springframework.transaction.PlatformTransactionManager transactionManager;

    @InjectMocks private ReminderScheduler scheduler;

    private Garage garage;
    private Client client;
    private AutomationSettings settings;

    @BeforeEach
    void setUp() {
        garage = Garage.builder().name("Garage Martin").slug("garage-martin").build();
        garage.setId(UUID.randomUUID());

        client = Client.builder().firstName("Marie").lastName("Dupont").email("marie@example.fr").build();
        client.setId(UUID.randomUUID());

        settings = AutomationSettings.builder()
                .motReminderEnabled(true)
                .motReminderDaysBefore(30)
                .maintenanceReminderEnabled(true)
                .maintenanceReminderDaysBefore(30)
                .build();
    }

    private Vehicle vehicleWithMot(LocalDate motDate) {
        Vehicle v = Vehicle.builder()
                .brand("Peugeot").model("208")
                .client(client).garage(garage)
                .nextMotDate(motDate)
                .build();
        v.setId(UUID.randomUUID());
        return v;
    }

    private Vehicle vehicleWithService(LocalDate serviceDate) {
        Vehicle v = Vehicle.builder()
                .brand("Yamaha").model("MT-07")
                .client(client).garage(garage)
                .nextServiceDate(serviceDate)
                .build();
        v.setId(UUID.randomUUID());
        return v;
    }

    @Test
    @DisplayName("CT : une échéance plus proche que le préavis déclenche quand même le rappel")
    void motReminderFiresForDueDateCloserThanNoticePeriod() {
        // Échéance à 20 jours, préavis réglé à 30 : l'ancienne égalité stricte ne la voyait jamais.
        Vehicle vehicle = vehicleWithMot(LocalDate.now().plusDays(20));
        when(vehicleRepository.findByNextMotDateBetween(any(), any())).thenReturn(List.of(vehicle));
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(java.util.Optional.of(vehicle));
        when(automationSettingsService.getOrCreateForGarage(garage.getId())).thenReturn(settings);
        when(emailService.canEmailClient(client)).thenReturn(true);
        when(reminderDedupService.tryReserve(anyString(), eq("VEHICLE"), eq(vehicle.getId()))).thenReturn(true);
        when(appProperties.getUrl()).thenReturn("https://app.test");

        scheduler.sendMotReminders();

        verify(emailService).sendMotReminderEmail(
                eq("marie@example.fr"), eq("Marie"), eq("Garage Martin"),
                anyString(), anyString(), anyString(), eq(20), any());
    }

    @Test
    @DisplayName("CT : une échéance au-delà du préavis n'envoie rien")
    void motReminderSkipsDueDateBeyondNoticePeriod() {
        Vehicle vehicle = vehicleWithMot(LocalDate.now().plusDays(60));
        when(vehicleRepository.findByNextMotDateBetween(any(), any())).thenReturn(List.of(vehicle));
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(java.util.Optional.of(vehicle));
        when(automationSettingsService.getOrCreateForGarage(garage.getId())).thenReturn(settings);
        when(emailService.canEmailClient(client)).thenReturn(true);

        scheduler.sendMotReminders();

        verify(emailService, never()).sendMotReminderEmail(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyInt(), any());
    }

    @Test
    @DisplayName("CT : un vélo ne reçoit jamais de rappel de contrôle technique")
    void motReminderSkipsBikes() {
        Vehicle vehicle = vehicleWithMot(LocalDate.now().plusDays(10));
        vehicle.setVehicleType(com.monpetitatelier.entity.enums.VehicleType.CYCLE);
        when(vehicleRepository.findByNextMotDateBetween(any(), any())).thenReturn(List.of(vehicle));
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(java.util.Optional.of(vehicle));

        scheduler.sendMotReminders();

        verify(emailService, never()).sendMotReminderEmail(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyInt(), any());
        verify(reminderDedupService, never()).tryReserve(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("CT : un client désinscrit ne reçoit plus de rappel")
    void motReminderRespectsEmailOptOut() {
        Vehicle vehicle = vehicleWithMot(LocalDate.now().plusDays(10));
        when(vehicleRepository.findByNextMotDateBetween(any(), any())).thenReturn(List.of(vehicle));
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(java.util.Optional.of(vehicle));
        when(emailService.canEmailClient(client)).thenReturn(false);

        scheduler.sendMotReminders();

        verify(emailService, never()).sendMotReminderEmail(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyInt(), any());
        verify(reminderDedupService, never()).tryReserve(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("CT : la clé d'idempotence porte la date d'échéance, pas les jours restants")
    void motReminderDedupKeyIsAnchoredOnDueDate() {
        LocalDate due = LocalDate.now().plusDays(12);
        Vehicle vehicle = vehicleWithMot(due);
        when(vehicleRepository.findByNextMotDateBetween(any(), any())).thenReturn(List.of(vehicle));
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(java.util.Optional.of(vehicle));
        when(automationSettingsService.getOrCreateForGarage(garage.getId())).thenReturn(settings);
        when(emailService.canEmailClient(client)).thenReturn(true);
        when(reminderDedupService.tryReserve(anyString(), anyString(), any())).thenReturn(true);
        when(appProperties.getUrl()).thenReturn("https://app.test");

        scheduler.sendMotReminders();

        // Clé stable d'un jour sur l'autre : sans cela le rappel repartirait chaque matin.
        verify(reminderDedupService).tryReserve("MOT_" + due, "VEHICLE", vehicle.getId());
    }

    @Test
    @DisplayName("Révision : une échéance plus proche que le préavis déclenche quand même le rappel")
    void maintenanceReminderFiresForDueDateCloserThanNoticePeriod() {
        Vehicle vehicle = vehicleWithService(LocalDate.now().plusDays(5));
        when(vehicleRepository.findByNextServiceDateBetween(any(), any())).thenReturn(List.of(vehicle));
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(java.util.Optional.of(vehicle));
        when(automationSettingsService.getOrCreateForGarage(garage.getId())).thenReturn(settings);
        when(emailService.canEmailClient(client)).thenReturn(true);
        when(reminderDedupService.tryReserve(anyString(), anyString(), any())).thenReturn(true);
        when(appProperties.getUrl()).thenReturn("https://app.test");

        scheduler.sendMaintenanceReminders();

        verify(emailService).sendMaintenanceReminderEmail(
                eq("marie@example.fr"), eq("Marie"), eq("Garage Martin"),
                anyString(), anyString(), anyString(), eq(5), any(), eq(false));
    }

    @Test
    @DisplayName("Révision : un client désinscrit ne reçoit plus de rappel")
    void maintenanceReminderRespectsEmailOptOut() {
        Vehicle vehicle = vehicleWithService(LocalDate.now().plusDays(5));
        when(vehicleRepository.findByNextServiceDateBetween(any(), any())).thenReturn(List.of(vehicle));
        when(vehicleRepository.findById(vehicle.getId())).thenReturn(java.util.Optional.of(vehicle));
        when(emailService.canEmailClient(client)).thenReturn(false);

        scheduler.sendMaintenanceReminders();

        verify(emailService, never()).sendMaintenanceReminderEmail(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyInt(), any(), anyBoolean());
    }
}
