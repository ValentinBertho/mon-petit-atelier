package com.monpetitatelier.scheduler;

import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.AutomationSettings;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Désinscription e-mail : aucun envoi non contractuel à un client en {@code emailOptOut}.
 *
 * <p>La désinscription n'était ni proposée ni honorée avant la v0.53 : {@code canEmailClient()}
 * n'était consulté que par {@code NotificationTriggerService}, alors que le
 * {@code ReminderScheduler} appelait {@code EmailService} en direct. Un client passé par
 * {@code /public/unsubscribe} — qui lui répondait pourtant « Vous avez bien été désabonné » —
 * continuait de recevoir relances d'impayés, rappels CT et révision, relance de devis et rappel
 * de RDV. Les rappels CT et révision sont couverts par {@link DueDateReminderSchedulerTest} ; les
 * trois familles restantes le sont ici.
 *
 * <p>{@code canEmailClient} n'est pas simulé : le vrai code tourne
 * ({@code thenCallRealMethod}), pour que le test porte bien sur {@code emailOptOut} et non sur un
 * booléen décidé par le test lui-même.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmailOptOutTest {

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

    @BeforeEach
    void setUp() {
        garage = Garage.builder().name("Garage Martin").slug("garage-martin").phone("0299000000").build();
        garage.setId(UUID.randomUUID());

        client = Client.builder()
                .firstName("Marie").lastName("Durand")
                .email("marie@example.fr")
                .unsubscribeToken("jeton-desinscription")
                .build();
        client.setId(UUID.randomUUID());

        AutomationSettings settings = AutomationSettings.builder()
                .appointmentReminderH2(true)
                .quoteFollowupJ2(true)
                .invoiceUnpaidReminderJ3(true)
                .invoiceUnpaidReminderJ7(true)
                .invoiceUnpaidReminderJ14(true)
                .invoiceUnpaidReminderJ30(true)
                .build();

        when(automationSettingsService.getOrCreateForGarage(garage.getId())).thenReturn(settings);
        when(emailService.canEmailClient(any(Client.class))).thenCallRealMethod();
        when(emailService.buildUnsubscribeLink(any(Client.class), anyString())).thenCallRealMethod();
        when(reminderDedupService.tryReserve(anyString(), anyString(), any(UUID.class))).thenReturn(true);
        when(magicLinkService.createMagicLink(any(), any(), any(), any(), anyInt()))
                .thenReturn("https://app.test/magic/abc");
        when(appProperties.getUrl()).thenReturn("https://app.test");
    }

    @Nested
    @DisplayName("Rappel de RDV H-2")
    class AppointmentReminderH2 {

        @BeforeEach
        void givenAnUpcomingAppointment() {
            Appointment appointment = Appointment.builder()
                    .garage(garage).client(client)
                    .status(AppointmentStatus.CONFIRMED)
                    .startTime(LocalDateTime.now().plusHours(2))
                    .endTime(LocalDateTime.now().plusHours(3))
                    .build();
            appointment.setId(UUID.randomUUID());
            when(appointmentRepository.findConfirmedStartingBetween(any(), any()))
                    .thenReturn(List.of(appointment));
            when(appointmentRepository.findById(appointment.getId())).thenReturn(java.util.Optional.of(appointment));
        }

        @Test
        @DisplayName("Un client désinscrit ne le reçoit pas")
        void optedOutClientIsSkipped() {
            client.setEmailOptOut(true);

            scheduler.sendAppointmentRemindersH2();

            verify(emailService, never()).sendAppointmentReminderH2Email(
                    anyString(), anyString(), anyString(), anyString(), anyString(), anyString(), any(), any());
        }

        @Test
        @DisplayName("Un client inscrit le reçoit, avec son lien de désinscription")
        void subscribedClientReceivesItWithUnsubscribeLink() {
            scheduler.sendAppointmentRemindersH2();

            verify(emailService).sendAppointmentReminderH2Email(
                    eq("marie@example.fr"), eq("Marie"), eq("Garage Martin"),
                    anyString(), anyString(), anyString(), any(),
                    contains("/desinscription?token=jeton-desinscription"));
        }
    }

    @Nested
    @DisplayName("Relance de devis J+2")
    class QuoteFollowup {

        @BeforeEach
        void givenAQuoteSentTwoDaysAgo() {
            Quote quote = Quote.builder()
                    .garage(garage).client(client)
                    .quoteNumber("DEV-20260905-0001")
                    .status(QuoteStatus.SENT)
                    .totalTtc(new BigDecimal("480.00"))
                    .validUntil(LocalDate.now().plusDays(28))
                    .sentAt(LocalDateTime.now().minusDays(2))
                    .build();
            quote.setId(UUID.randomUUID());
            when(quoteRepository.findSentOn(any())).thenReturn(List.of(quote));
            when(quoteRepository.findById(quote.getId())).thenReturn(java.util.Optional.of(quote));
        }

        @Test
        @DisplayName("Un client désinscrit ne la reçoit pas")
        void optedOutClientIsSkipped() {
            client.setEmailOptOut(true);

            scheduler.sendQuoteFollowups();

            verify(emailService, never()).sendQuoteFollowupEmail(
                    anyString(), anyString(), anyString(), anyString(), anyString(), anyString(),
                    anyString(), anyInt(), any());
        }

        @Test
        @DisplayName("Un client inscrit la reçoit, avec son lien de désinscription")
        void subscribedClientReceivesItWithUnsubscribeLink() {
            scheduler.sendQuoteFollowups();

            verify(emailService).sendQuoteFollowupEmail(
                    eq("marie@example.fr"), eq("Marie"), eq("Garage Martin"),
                    eq("DEV-20260905-0001"), anyString(), anyString(), anyString(), eq(2),
                    contains("/desinscription?token=jeton-desinscription"));
        }
    }

    @Nested
    @DisplayName("Relance d'impayé J+3 à J+30")
    class UnpaidInvoiceReminder {

        @BeforeEach
        void givenAnUnpaidInvoice() {
            Invoice invoice = Invoice.builder()
                    .garage(garage).client(client)
                    .invoiceNumber("FA-202609-0001")
                    .status(InvoiceStatus.ISSUED)
                    .totalTtc(new BigDecimal("1200.00"))
                    .dueDate(LocalDate.now().minusDays(1))
                    .sentAt(LocalDateTime.now().minusDays(3))
                    .build();
            invoice.setId(UUID.randomUUID());
            when(invoiceRepository.findUnpaidSentOn(LocalDate.now().minusDays(3)))
                    .thenReturn(List.of(invoice));
            when(invoiceRepository.findById(invoice.getId())).thenReturn(java.util.Optional.of(invoice));
            when(invoiceRepository.findUnpaidSentOn(LocalDate.now().minusDays(7))).thenReturn(List.of());
            when(invoiceRepository.findUnpaidSentOn(LocalDate.now().minusDays(14))).thenReturn(List.of());
            when(invoiceRepository.findUnpaidSentOn(LocalDate.now().minusDays(30))).thenReturn(List.of());
        }

        @Test
        @DisplayName("Un client désinscrit ne la reçoit pas")
        void optedOutClientIsSkipped() {
            client.setEmailOptOut(true);

            scheduler.sendInvoiceUnpaidReminders();

            verify(emailService, never()).sendInvoiceUnpaidReminderEmail(
                    anyString(), anyString(), anyString(), anyString(), anyString(), anyString(),
                    anyString(), anyInt(), any());
        }

        @Test
        @DisplayName("Un client inscrit la reçoit, avec son lien de désinscription")
        void subscribedClientReceivesItWithUnsubscribeLink() {
            scheduler.sendInvoiceUnpaidReminders();

            verify(emailService).sendInvoiceUnpaidReminderEmail(
                    eq("marie@example.fr"), eq("Marie"), eq("Garage Martin"),
                    eq("FA-202609-0001"), anyString(), anyString(), anyString(), eq(3),
                    contains("/desinscription?token=jeton-desinscription"));
        }
    }

    @Nested
    @DisplayName("canEmailClient — la primitive dont dépendent toutes ces familles")
    class CanEmailClient {

        private final EmailService realEmailService =
                new EmailService(null, null, null, null, null, null);

        @Test
        @DisplayName("Un client inscrit avec une adresse est joignable")
        void subscribedClientWithAddressIsReachable() {
            assertThat(realEmailService.canEmailClient(client)).isTrue();
        }

        @Test
        @DisplayName("Un client désinscrit ne l'est pas")
        void optedOutClientIsNotReachable() {
            client.setEmailOptOut(true);
            assertThat(realEmailService.canEmailClient(client)).isFalse();
        }

        @Test
        @DisplayName("Une adresse absente ou vide ne l'est pas non plus")
        void missingAddressIsNotReachable() {
            client.setEmail(null);
            assertThat(realEmailService.canEmailClient(client)).isFalse();

            client.setEmail("   ");
            assertThat(realEmailService.canEmailClient(client)).isFalse();
        }
    }
}
