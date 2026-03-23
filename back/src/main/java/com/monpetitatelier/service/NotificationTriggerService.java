package com.monpetitatelier.service;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.NotificationType;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.UserRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Centralized service that creates in-app notifications and sends
 * the corresponding email for each business event.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationTriggerService {

    private final NotificationService notificationService;
    private final EmailService emailService;
    private final UserRepository userRepository;
    private final PushNotificationService pushNotificationService;

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    // -----------------------------------------------------------------------
    // Invoice issued
    // -----------------------------------------------------------------------
    public void notifyInvoiceIssued(Invoice invoice) {
        if (invoice.getClient() == null) return;
        Client client = invoice.getClient();
        String garageName = invoice.getGarage() != null ? invoice.getGarage().getName() : "Le garage";
        String invoiceNumber = invoice.getInvoiceNumber();
        String totalTtc = invoice.getTotalTtc() != null
                ? String.format("%.2f", invoice.getTotalTtc()) : "0.00";
        String dueDate = invoice.getDueDate() != null
                ? invoice.getDueDate().format(DATE_FMT) : "-";

        // In-app notification (if client has an account)
        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(NotificationType.INVOICE_ISSUED)
                    .title("Nouvelle facture émise")
                    .message(String.format("Votre facture %s d'un montant de %s € a été émise par %s. Échéance : %s.",
                            invoiceNumber, totalTtc, garageName, dueDate))
                    .user(client.getUser())
                    .garage(invoice.getGarage())
                    .sentByEmail(true)
                    .build();
            notificationService.createNotification(notification);
        }

        // Email
        if (client.getEmail() != null && !client.getEmail().isBlank()) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendInvoiceIssuedEmail(
                        client.getEmail(), firstName, garageName,
                        invoiceNumber, totalTtc, dueDate);
            } catch (Exception e) {
                log.warn("Email invoice non envoyé à {} : {}", client.getEmail(), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Repair order status changed
    // -----------------------------------------------------------------------
    public void notifyRepairOrderStatusChanged(RepairOrder order, RepairOrderStatus newStatus) {
        if (order.getClient() == null) return;
        Client client = order.getClient();
        String garageName = order.getGarage() != null ? order.getGarage().getName() : "Le garage";
        String orderNumber = order.getOrderNumber();
        String statusLabel = translateRepairOrderStatus(newStatus);

        // In-app notification
        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(NotificationType.REPAIR_ORDER_STATUS_CHANGED)
                    .title("Mise à jour de votre ordre de réparation")
                    .message(String.format("Le statut de votre ordre de réparation %s est passé à : %s.",
                            orderNumber, statusLabel))
                    .user(client.getUser())
                    .garage(order.getGarage())
                    .sentByEmail(true)
                    .build();
            notificationService.createNotification(notification);
        }

        // Email
        if (client.getEmail() != null && !client.getEmail().isBlank()) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendRepairOrderStatusChangedEmail(
                        client.getEmail(), firstName, garageName,
                        orderNumber, newStatus.name());
            } catch (Exception e) {
                log.warn("Email OR non envoyé à {} : {}", client.getEmail(), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Appointment status changed
    // -----------------------------------------------------------------------
    public void notifyAppointmentStatusChanged(Appointment appointment, AppointmentStatus newStatus) {
        if (appointment.getClient() == null) return;
        Client client = appointment.getClient();
        String garageName = appointment.getGarage() != null ? appointment.getGarage().getName() : "Le garage";
        String appointmentDate = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DATETIME_FMT) : "-";
        String serviceName = appointment.getService() != null ? appointment.getService().getName() : "Prestation";
        String statusLabel = translateAppointmentStatus(newStatus);

        NotificationType notifType = switch (newStatus) {
            case CONFIRMED -> NotificationType.APPOINTMENT_CONFIRMATION;
            case CANCELLED -> NotificationType.APPOINTMENT_CANCELLED;
            default -> NotificationType.APPOINTMENT_STATUS_CHANGED;
        };

        // In-app notification
        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(notifType)
                    .title("Mise à jour de votre rendez-vous")
                    .message(String.format("Votre rendez-vous du %s (%s) chez %s est maintenant : %s.",
                            appointmentDate, serviceName, garageName, statusLabel))
                    .user(client.getUser())
                    .garage(appointment.getGarage())
                    .sentByEmail(newStatus == AppointmentStatus.CONFIRMED || newStatus == AppointmentStatus.CANCELLED)
                    .build();
            notificationService.createNotification(notification);
        }

        // Email only for meaningful status changes
        if ((newStatus == AppointmentStatus.CONFIRMED || newStatus == AppointmentStatus.CANCELLED)
                && client.getEmail() != null && !client.getEmail().isBlank()) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendAppointmentConfirmationEmail(
                        client.getEmail(), firstName, garageName, appointmentDate, serviceName);
            } catch (Exception e) {
                log.warn("Email RDV non envoyé à {} : {}", client.getEmail(), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Appointment reminder J-1
    // -----------------------------------------------------------------------
    public void notifyAppointmentReminder(Appointment appointment) {
        if (appointment.getClient() == null) return;
        Client client = appointment.getClient();
        String garageName = appointment.getGarage() != null ? appointment.getGarage().getName() : "Le garage";
        String appointmentDate = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DATETIME_FMT) : "-";
        String serviceName = appointment.getService() != null ? appointment.getService().getName() : "Prestation";

        // In-app notification
        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(NotificationType.APPOINTMENT_REMINDER)
                    .title("Rappel de rendez-vous")
                    .message(String.format("Votre rendez-vous est demain le %s chez %s pour : %s.",
                            appointmentDate, garageName, serviceName))
                    .user(client.getUser())
                    .garage(appointment.getGarage())
                    .sentByEmail(true)
                    .build();
            notificationService.createNotification(notification);
        }

        // Email
        if (client.getEmail() != null && !client.getEmail().isBlank()) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendAppointmentReminderEmail(
                        client.getEmail(), firstName, garageName, appointmentDate, serviceName);
            } catch (Exception e) {
                log.warn("Email rappel RDV non envoyé à {} : {}", client.getEmail(), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Quote expiration reminder
    // -----------------------------------------------------------------------
    public void notifyQuoteExpirationReminder(Quote quote, int daysLeft) {
        if (quote.getClient() == null) return;
        Client client = quote.getClient();
        String garageName = quote.getGarage() != null ? quote.getGarage().getName() : "Le garage";
        String quoteNumber = quote.getQuoteNumber();
        String totalTtc = quote.getTotalTtc() != null
                ? String.format("%.2f", quote.getTotalTtc()) : "0.00";
        String expiryDate = quote.getValidUntil() != null
                ? quote.getValidUntil().format(DATE_FMT) : "-";

        // In-app notification
        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(NotificationType.QUOTE_EXPIRATION_REMINDER)
                    .title("Votre devis expire bientôt")
                    .message(String.format("Votre devis %s (%s €) expire dans %d jour(s) le %s.",
                            quoteNumber, totalTtc, daysLeft, expiryDate))
                    .user(client.getUser())
                    .garage(quote.getGarage())
                    .sentByEmail(true)
                    .build();
            notificationService.createNotification(notification);
        }

        // Email
        if (client.getEmail() != null && !client.getEmail().isBlank()) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendQuoteExpirationReminderEmail(
                        client.getEmail(), firstName, garageName,
                        quoteNumber, totalTtc, expiryDate, daysLeft);
            } catch (Exception e) {
                log.warn("Email devis non envoyé à {} : {}", client.getEmail(), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Garage-side notifications (notify staff of important events)
    // -----------------------------------------------------------------------

    /**
     * Notify garage owner/admins when a NEW appointment is created (pending).
     */
    public void notifyGarageNewAppointment(Appointment appointment) {
        if (appointment.getGarage() == null) return;
        Garage garage = appointment.getGarage();
        String clientName = appointment.getClient() != null
                ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                : "Nouveau client";
        String date = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DATETIME_FMT) : "-";
        String service = appointment.getService() != null ? appointment.getService().getName() : "Prestation";

        notifyGarageStaff(garage, NotificationType.APPOINTMENT_STATUS_CHANGED,
                "Nouveau rendez-vous",
                String.format("Nouveau RDV de %s le %s — %s.", clientName, date, service));
    }

    /**
     * Notify garage when client cancels an appointment.
     */
    public void notifyGarageAppointmentCancelledByClient(Appointment appointment) {
        if (appointment.getGarage() == null) return;
        Garage garage = appointment.getGarage();
        String clientName = appointment.getClient() != null
                ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                : "Un client";
        String date = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DATETIME_FMT) : "-";

        notifyGarageStaff(garage, NotificationType.APPOINTMENT_CANCELLED,
                "Rendez-vous annulé",
                String.format("%s a annulé son rendez-vous du %s.", clientName, date));
    }

    /**
     * Notify garage when client accepts a quote.
     */
    public void notifyGarageQuoteAccepted(Quote quote) {
        if (quote.getGarage() == null) return;
        Garage garage = quote.getGarage();
        String clientName = quote.getClient() != null
                ? quote.getClient().getFirstName() + " " + quote.getClient().getLastName()
                : "Un client";
        String totalTtc = quote.getTotalTtc() != null
                ? String.format("%.2f", quote.getTotalTtc()) : "0.00";

        notifyGarageStaff(garage, NotificationType.QUOTE_SENT,
                "Devis accepté ✅",
                String.format("%s a accepté le devis %s (%s €).", clientName, quote.getQuoteNumber(), totalTtc));
    }

    /** Create in-app notification for all GARAGE_OWNER + MECHANIC users of a garage. */
    private void notifyGarageStaff(Garage garage, NotificationType type, String title, String message) {
        List<User> staff = userRepository.findByGarageId(garage.getId());
        for (User user : staff) {
            if (user.getRole() == UserRole.GARAGE_OWNER || user.getRole() == UserRole.MECHANIC) {
                Notification notification = Notification.builder()
                        .type(type)
                        .title(title)
                        .message(message)
                        .user(user)
                        .garage(garage)
                        .sentByEmail(false)
                        .build();
                try {
                    notificationService.createNotification(notification);
                } catch (Exception e) {
                    log.warn("Failed to notify garage staff user={}: {}", user.getId(), e.getMessage());
                }
            }
        }
        // Also send push notification to all subscribed devices of this garage
        try {
            pushNotificationService.sendToGarageStaff(garage.getId(), title, message);
        } catch (Exception e) {
            log.warn("Push notification échoué pour garage={}: {}", garage.getId(), e.getMessage());
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------
    private String translateRepairOrderStatus(RepairOrderStatus status) {
        return switch (status) {
            case DRAFT -> "Brouillon";
            case PENDING -> "En attente";
            case IN_PROGRESS -> "En cours";
            case WAITING_PARTS -> "En attente de pièces";
            case COMPLETED -> "Terminé";
            case INVOICED -> "Facturé";
            case CANCELLED -> "Annulé";
        };
    }

    private String translateAppointmentStatus(AppointmentStatus status) {
        return switch (status) {
            case PENDING -> "En attente";
            case CONFIRMED -> "Confirmé";
            case IN_PROGRESS -> "En cours";
            case COMPLETED -> "Terminé";
            case CANCELLED -> "Annulé";
        };
    }
}
