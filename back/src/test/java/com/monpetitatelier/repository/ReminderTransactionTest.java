package com.monpetitatelier.repository;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.AutomationSettings;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.scheduler.ReminderScheduler;
import com.monpetitatelier.service.AutomationSettingsService;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.GdprService;
import com.monpetitatelier.service.MagicLinkService;
import com.monpetitatelier.service.NotificationTriggerService;
import com.monpetitatelier.service.ReminderDedupService;
import com.monpetitatelier.service.SlotReservationService;
import com.monpetitatelier.service.SmsService;
import com.monpetitatelier.service.admin.ServerErrorRecorder;
import com.monpetitatelier.service.cash.CashJournalPurge;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Rappels CT et entretien sur une vraie base, sans transaction autour du test : c'est le cas de la
 * production, où la tâche planifiée n'en a pas.
 *
 * <p>Régression : en production, chaque rappel échouait sur « LazyInitializationException » (le
 * client du véhicule ne pouvait plus être lu), tous les jours, sans que personne ne le voie. Les tests
 * à base de simulations ne pouvaient pas le montrer : ils n'ont pas de session Hibernate.
 */
@JpaSliceTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import(ReminderScheduler.class)
class ReminderTransactionTest {

    @Autowired private ReminderScheduler scheduler;
    @Autowired private EntityManager em;
    @Autowired private TransactionTemplate tx;
    @Autowired private JdbcTemplate jdbc;

    @MockBean private AutomationSettingsService automationSettingsService;
    @MockBean private NotificationTriggerService notificationTriggerService;
    @MockBean private EmailService emailService;
    @MockBean private SmsService smsService;
    @MockBean private MagicLinkService magicLinkService;
    @MockBean private ReminderDedupService reminderDedupService;
    @MockBean private AppProperties appProperties;
    @MockBean private SlotReservationService slotReservationService;
    @MockBean private GdprService gdprService;
    @MockBean private CashJournalPurge cashJournalPurge;
    @MockBean private ServerErrorRecorder serverErrorRecorder;

    private Client client;

    @BeforeEach
    void setUp() {
        when(automationSettingsService.getOrCreateForGarage(any())).thenReturn(AutomationSettings.builder()
                .motReminderEnabled(true).motReminderDaysBefore(30)
                .maintenanceReminderEnabled(true).maintenanceReminderDaysBefore(30)
                .build());
        when(emailService.canEmailClient(any())).thenReturn(true);
        when(reminderDedupService.tryReserve(anyString(), anyString(), any())).thenReturn(true);
        when(appProperties.getUrl()).thenReturn("https://app.test");

        tx.executeWithoutResult(status -> {
            Garage garage = em.merge(JpaTestFixtures.garage("Garage des Tilleuls", "garage-des-tilleuls"));
            client = em.merge(JpaTestFixtures.client(garage, "Camille", "Durand"));
            Vehicle vehicle = JpaTestFixtures.vehicle(garage, client, "AB-123-CD");
            vehicle.setNextMotDate(LocalDate.now().plusDays(10));
            vehicle.setNextServiceDate(LocalDate.now().plusDays(12));
            em.persist(vehicle);
        });
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("vehicles", "clients", "garages")) {
            jdbc.update("DELETE FROM " + table);
        }
    }

    @Test
    @DisplayName("Le rappel de contrôle technique part, le client du véhicule est lu")
    void motReminderIsSent() {
        scheduler.sendMotReminders();

        verify(emailService).sendMotReminderEmail(eq(client.getEmail()), eq("Camille"), eq("Garage des Tilleuls"),
                anyString(), anyString(), anyString(), eq(10), any());
    }

    @Test
    @DisplayName("Le rappel d'entretien part, le client du véhicule est lu")
    void maintenanceReminderIsSent() {
        scheduler.sendMaintenanceReminders();

        verify(emailService).sendMaintenanceReminderEmail(eq(client.getEmail()), eq("Camille"),
                eq("Garage des Tilleuls"), anyString(), anyString(), anyString(), eq(12), any(), anyBoolean());
    }

    @Test
    @DisplayName("Un rappel en échec est compté comme erreur, pour l'alerte de l'équipe")
    void failedReminderIsRecorded() {
        doThrow(new IllegalStateException("envoi refusé")).when(emailService).sendMotReminderEmail(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), anyInt(), any());

        scheduler.sendMotReminders();

        verify(serverErrorRecorder).record(eq(0), eq(ServerErrorRecorder.TASK_METHOD),
                eq("Rappel de contrôle technique"), any(IllegalStateException.class), eq(null));
    }
}
