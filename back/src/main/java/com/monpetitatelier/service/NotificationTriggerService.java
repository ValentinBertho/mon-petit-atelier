package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.EmailDelivery;
import com.monpetitatelier.util.LogMask;
import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.MessageSender;
import com.monpetitatelier.entity.enums.NotificationType;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.UserRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    private final MagicLinkService magicLinkService;

    private final NotificationService notificationService;
    private final EmailService emailService;
    private final UserRepository userRepository;
    private final PushNotificationService pushNotificationService;
    private final PdfGeneratorService pdfGeneratorService;
    private final AppProperties appProperties;
    private final SmsService smsService;

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");

    // -----------------------------------------------------------------------
    // Invoice issued
    // -----------------------------------------------------------------------
    @Transactional(readOnly = true)
    public EmailDelivery notifyInvoiceIssued(Invoice invoice) {
        if (invoice.getClient() == null) return EmailDelivery.NO_ADDRESS;
        Client client = invoice.getClient();
        log.info("[NOTIF] notifyInvoiceIssued → client={} invoice={}", LogMask.email(client.getEmail()), invoice.getInvoiceNumber());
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
        if (emailService.canEmailClient(client)) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                String viewLink = appProperties.getUrl() + "/mon-espace/factures/" + invoice.getId();
                byte[] pdfBytes = pdfGeneratorService.generateInvoicePdf(invoice);
                emailService.sendInvoiceWithPdfEmail(
                        invoice.getGarage() != null ? invoice.getGarage().getId() : null,
                        client.getEmail(), firstName, garageName,
                        invoiceNumber, totalTtc, dueDate, viewLink, pdfBytes);
                return EmailDelivery.SENT;
            } catch (Exception e) {
                log.warn("Email invoice non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
                return EmailDelivery.FAILED;
            }
        }
        return EmailDelivery.NO_ADDRESS;
    }

    // -----------------------------------------------------------------------
    // Repair order status changed
    // -----------------------------------------------------------------------
    @Transactional(readOnly = true)
    public void notifyRepairOrderStatusChanged(RepairOrder order, RepairOrderStatus newStatus) {
        if (order.getClient() == null) return;
        Client client = order.getClient();
        log.info("[NOTIF] notifyRepairOrderStatusChanged → or={} status={} client={}", order.getOrderNumber(), newStatus, LogMask.email(client.getEmail()));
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
        if (emailService.canEmailClient(client)) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendRepairOrderStatusChangedEmail(
                        order.getGarage() != null ? order.getGarage().getId() : null,
                        client.getEmail(), firstName, garageName,
                        orderNumber, newStatus.name(),
                        order.getVehicle() != null && order.getVehicle().isCycle());
            } catch (Exception e) {
                log.warn("Email OR non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
            }
        }

        // SMS "véhicule prêt" uniquement lorsque l'OR passe à Terminé
        if (newStatus == RepairOrderStatus.COMPLETED) {
            try {
                smsService.sendVehicleReady(order);
            } catch (Exception e) {
                log.warn("SMS véhicule prêt non envoyé (or={}) : {}", order.getOrderNumber(), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Appointment status changed
    // -----------------------------------------------------------------------
    @Transactional(readOnly = true)
    public void notifyAppointmentStatusChanged(Appointment appointment, AppointmentStatus newStatus) {
        if (appointment.getClient() == null) return;
        Client client = appointment.getClient();
        log.info("[NOTIF] notifyAppointmentStatusChanged → rdv={} status={} client={}", appointment.getId(), newStatus, LogMask.email(client.getEmail()));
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
                && emailService.canEmailClient(client)) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                UUID apptGarageId = appointment.getGarage() != null ? appointment.getGarage().getId() : null;
                if (newStatus == AppointmentStatus.CANCELLED) {
                    emailService.sendAppointmentCancelledByGarageEmail(
                            apptGarageId, client.getEmail(), firstName, garageName, appointmentDate, serviceName);
                } else {
                    emailService.sendBookingEmail(appointment, magicLinkService.createAppointmentAccessLink(appointment));
                }
            } catch (Exception e) {
                log.warn("Email RDV non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
            }
        }

        // SMS de confirmation (gardé par les paramètres SMS du garage + présence d'un numéro)
        if (newStatus == AppointmentStatus.CONFIRMED) {
            try {
                smsService.sendAppointmentConfirmation(appointment);
            } catch (Exception e) {
                log.warn("SMS confirmation RDV non envoyé (rdv={}) : {}", appointment.getId(), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Appointment reminder J-1
    // -----------------------------------------------------------------------
    @Transactional(readOnly = true)
    public void notifyAppointmentReminder(Appointment appointment) {
        if (appointment.getClient() == null) return;
        Client client = appointment.getClient();
        log.info("[NOTIF] notifyAppointmentReminder → rdv={} client={}", appointment.getId(), LogMask.email(client.getEmail()));
        String garageName = appointment.getGarage() != null ? appointment.getGarage().getName() : "Le garage";
        String appointmentDate = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DATETIME_FMT) : "-";
        String serviceName = appointment.getService() != null ? appointment.getService().getName() : "Prestation";

        // In-app notification
        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(NotificationType.APPOINTMENT_REMINDER)
                    .title("Rappel de rendez-vous")
                    .message(String.format(appointment.getStatus() == com.monpetitatelier.entity.enums.AppointmentStatus.PENDING
                                    ? "Votre rendez-vous demandé pour demain le %s chez %s (%s) n'est pas encore confirmé par l'atelier."
                                    : "Votre rendez-vous est demain le %s chez %s pour : %s.",
                            appointmentDate, garageName, serviceName))
                    .user(client.getUser())
                    .garage(appointment.getGarage())
                    .sentByEmail(true)
                    .build();
            notificationService.createNotification(notification);
        }

        // Email
        if (emailService.canEmailClient(client)) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendAppointmentReminderEmail(
                        appointment.getGarage() != null ? appointment.getGarage().getId() : null,
                        client.getEmail(), firstName, garageName, appointmentDate, serviceName,
                        magicLinkService.createAppointmentAccessLink(appointment),
                        appointment.getStatus() == com.monpetitatelier.entity.enums.AppointmentStatus.PENDING);
            } catch (Exception e) {
                log.warn("Email rappel RDV non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
            }
        }
    }

    // -----------------------------------------------------------------------
    // Quote expiration reminder
    // -----------------------------------------------------------------------
    @Transactional(readOnly = true)
    public void notifyQuoteExpirationReminder(Quote quote, int daysLeft) {
        if (quote.getClient() == null) return;
        Client client = quote.getClient();
        log.info("[NOTIF] notifyQuoteExpirationReminder → devis={} daysLeft={} client={}", quote.getQuoteNumber(), daysLeft, LogMask.email(client.getEmail()));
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
        if (emailService.canEmailClient(client)) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendQuoteExpirationReminderEmail(
                        quote.getGarage() != null ? quote.getGarage().getId() : null,
                        client.getEmail(), firstName, garageName,
                        quoteNumber, totalTtc, expiryDate, daysLeft);
            } catch (Exception e) {
                log.warn("Email devis non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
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
        log.info("[NOTIF] notifyGarageNewAppointment → garage={} rdv={}", garage.getName(), appointment.getId());
        String clientName = appointment.getClient() != null
                ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                : "Nouveau client";
        String date = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DATETIME_FMT) : "-";
        String service = appointment.getService() != null ? appointment.getService().getName() : "Prestation";

        notifyGarageStaff(garage, NotificationType.APPOINTMENT_STATUS_CHANGED,
                "Nouveau rendez-vous",
                String.format("Nouveau RDV de %s le %s — %s.", clientName, date, service),
                "APPOINTMENT", appointment.getId());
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
                String.format("%s a annulé son rendez-vous du %s.", clientName, date),
                "APPOINTMENT", appointment.getId());
    }

    /** Le client a déplacé son rendez-vous depuis son espace. */
    public void notifyGarageAppointmentRescheduledByClient(Appointment appointment, java.time.LocalDateTime previousStart) {
        if (appointment.getGarage() == null) return;
        String clientName = appointment.getClient() != null
                ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                : "Un client";
        notifyGarageStaff(appointment.getGarage(), NotificationType.APPOINTMENT_STATUS_CHANGED,
                "Rendez-vous déplacé",
                String.format("%s a déplacé son rendez-vous du %s au %s.", clientName,
                        previousStart != null ? previousStart.format(DATETIME_FMT) : "-",
                        appointment.getStartTime().format(DATETIME_FMT)),
                "APPOINTMENT", appointment.getId());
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

        String orderNote = "";
        if (quote.getRepairOrder() != null && quote.isComplementary()) {
            orderNote = quote.getLinesAddedToOrderAt() != null
                    ? " Les travaux ont été ajoutés à l'OR " + quote.getRepairOrder().getOrderNumber() + "."
                    : " L'OR " + quote.getRepairOrder().getOrderNumber() + " est déjà clos : facturez ce devis à part.";
        }
        notifyGarageStaff(garage, NotificationType.QUOTE_ACCEPTED,
                "Devis accepté",
                String.format("%s a accepté le devis %s (%s €).%s", clientName, quote.getQuoteNumber(), totalTtc, orderNote),
                "QUOTE", quote.getId());
    }

    /** Prévient l'atelier d'une demande de devis faite depuis l'espace client. */
    public void notifyGarageQuoteRequested(Quote quote) {
        if (quote.getGarage() == null) return;
        String clientName = quote.getClient() != null
                ? quote.getClient().getFirstName() + " " + quote.getClient().getLastName()
                : "Un client";
        String message = quote.getClientRequestMessage() != null && !quote.getClientRequestMessage().isBlank()
                ? " : « " + abbreviate(quote.getClientRequestMessage(), 140) + " »" : ".";
        notifyGarageStaff(quote.getGarage(), NotificationType.QUOTE_REQUESTED,
                "Demande de devis",
                String.format("%s demande un devis%s", clientName, message),
                "QUOTE", quote.getId());
    }

    private static String abbreviate(String text, int max) {
        String flat = text.strip().replaceAll("\\s+", " ");
        return flat.length() > max ? flat.substring(0, max - 1) + "…" : flat;
    }

    /**
     * Create in-app notification for all GARAGE_OWNER + MECHANIC users of a garage.
     * {@code linkType} / {@code linkId} : la fiche qu'ouvre un clic sur la notification.
     */
    private void notifyGarageStaff(Garage garage, NotificationType type, String title, String message,
                                   String linkType, java.util.UUID linkId) {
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
                        .linkType(linkType)
                        .linkId(linkId)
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
    // Quote accepted / refused
    // -----------------------------------------------------------------------

    public void notifyQuoteAccepted(Quote quote) {
        if (quote.getClient() == null) return;
        Client client = quote.getClient();
        log.info("[NOTIF] notifyQuoteAccepted → devis={} client={}", quote.getQuoteNumber(), LogMask.email(client.getEmail()));
        String garageName = quote.getGarage() != null ? quote.getGarage().getName() : "Le garage";
        String quoteNumber = quote.getQuoteNumber();
        String totalTtc = quote.getTotalTtc() != null ? String.format("%.2f", quote.getTotalTtc()) : "0.00";

        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(NotificationType.QUOTE_ACCEPTED)
                    .title("Devis accepté")
                    .message(String.format("Votre acceptation du devis %s (%s €) a bien été enregistrée par %s.",
                            quoteNumber, totalTtc, garageName))
                    .user(client.getUser())
                    .garage(quote.getGarage())
                    .sentByEmail(true)
                    .build();
            notificationService.createNotification(notification);
        }

        // Email de confirmation "devis accepté" supprimé : le client vient de signer,
        // il sait déjà. La notification in-app ci-dessus suffit.

        notifyGarageQuoteAccepted(quote);
    }

    public void notifyQuoteRefused(Quote quote) {
        if (quote.getClient() == null) return;
        Client client = quote.getClient();
        log.info("[NOTIF] notifyQuoteRefused → devis={} client={}", quote.getQuoteNumber(), LogMask.email(client.getEmail()));
        String garageName = quote.getGarage() != null ? quote.getGarage().getName() : "Le garage";

        if (emailService.canEmailClient(client)) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendQuoteRefusedConfirmationEmail(
                        quote.getGarage() != null ? quote.getGarage().getId() : null,
                        client.getEmail(), firstName, garageName, quote.getQuoteNumber());
            } catch (Exception e) {
                log.warn("Email devis refusé non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
            }
        }

        notifyGarageQuoteRefused(quote);
    }

    private void notifyGarageQuoteRefused(Quote quote) {
        if (quote.getGarage() == null) return;
        Garage garage = quote.getGarage();
        String clientName = quote.getClient() != null
                ? quote.getClient().getFirstName() + " " + quote.getClient().getLastName()
                : "Un client";

        String reason = quote.getRefusalReason() != null && !quote.getRefusalReason().isBlank()
                ? " Raison : « " + quote.getRefusalReason() + " »." : "";
        notifyGarageStaff(garage, NotificationType.QUOTE_REFUSED,
                "Devis refusé",
                String.format("%s a refusé le devis %s.%s", clientName, quote.getQuoteNumber(), reason),
                "QUOTE", quote.getId());
    }

    // -----------------------------------------------------------------------
    // Invoice paid
    // -----------------------------------------------------------------------

    @Transactional(readOnly = true)
    public void notifyInvoicePaid(Invoice invoice) {
        if (invoice.getClient() == null) return;
        Client client = invoice.getClient();
        log.info("[NOTIF] notifyInvoicePaid → facture={} client={}", invoice.getInvoiceNumber(), LogMask.email(client.getEmail()));
        String garageName = invoice.getGarage() != null ? invoice.getGarage().getName() : "Le garage";
        String invoiceNumber = invoice.getInvoiceNumber();
        String totalTtc = invoice.getTotalTtc() != null ? String.format("%.2f", invoice.getTotalTtc()) : "0.00";
        String paymentDate = invoice.getPaymentDate() != null
                ? invoice.getPaymentDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                : java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        if (client.getUser() != null) {
            Notification notification = Notification.builder()
                    .type(NotificationType.INVOICE_PAID)
                    .title("Paiement enregistré")
                    .message(String.format("Votre règlement de la facture %s (%s €) a été enregistré.", invoiceNumber, totalTtc))
                    .user(client.getUser())
                    .garage(invoice.getGarage())
                    .sentByEmail(true)
                    .build();
            notificationService.createNotification(notification);
        }

        if (emailService.canEmailClient(client)) {
            String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";
            try {
                emailService.sendInvoicePaidReceiptEmail(
                        invoice.getGarage() != null ? invoice.getGarage().getId() : null,
                        client.getEmail(), firstName, garageName, invoiceNumber, totalTtc, paymentDate);
            } catch (Exception e) {
                log.warn("Email facture payée non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
            }
        }

        notifyGarageInvoicePaid(invoice);
    }

    private void notifyGarageInvoicePaid(Invoice invoice) {
        if (invoice.getGarage() == null) return;
        Garage garage = invoice.getGarage();
        String clientName = invoice.getClient() != null
                ? invoice.getClient().getFirstName() + " " + invoice.getClient().getLastName()
                : "Un client";
        String totalTtc = invoice.getTotalTtc() != null ? String.format("%.2f", invoice.getTotalTtc()) : "0.00";

        notifyGarageStaff(garage, NotificationType.INVOICE_PAID,
                "Facture réglée",
                String.format("%s a réglé la facture %s (%s €).", clientName, invoice.getInvoiceNumber(), totalTtc),
                "INVOICE", invoice.getId());
    }

    // -----------------------------------------------------------------------
    // Messages
    // -----------------------------------------------------------------------

    public void notifyClientNewMessageFromGarage(AppointmentMessage message) {
        if (message.getSender() != MessageSender.GARAGE) return;
        Appointment appointment = message.getAppointment();
        if (appointment == null || appointment.getClient() == null) return;
        Client client = appointment.getClient();

        if (!emailService.canEmailClient(client)) return;

        String garageName = appointment.getGarage() != null ? appointment.getGarage().getName() : "Le garage";
        String appointmentDate = appointment.getStartTime() != null
                ? appointment.getStartTime().format(DATETIME_FMT) : "-";
        String firstName = client.getFirstName() != null ? client.getFirstName() : "Client";

        try {
            emailService.sendNewMessageFromGarageEmail(
                    appointment.getGarage() != null ? appointment.getGarage().getId() : null,
                    client.getEmail(), firstName, garageName, message.getMessage(), appointmentDate);
        } catch (Exception e) {
            log.warn("Email nouveau message non envoyé à {} : {}", LogMask.email(client.getEmail()), e.getMessage());
        }
    }

    public void notifyGarageNewMessageFromClient(AppointmentMessage message) {
        if (message.getSender() != MessageSender.CLIENT) return;
        Appointment appointment = message.getAppointment();
        if (appointment == null || appointment.getGarage() == null) return;

        String clientName = appointment.getClient() != null
                ? appointment.getClient().getFirstName() + " " + appointment.getClient().getLastName()
                : "Un client";

        notifyGarageStaff(appointment.getGarage(), NotificationType.NEW_MESSAGE,
                "Nouveau message de " + clientName,
                String.format("%s vous a envoyé un message.", clientName),
                "APPOINTMENT", appointment.getId());
    }

    // -----------------------------------------------------------------------
    // Quote expired notification to garage
    // -----------------------------------------------------------------------

    public void notifyGarageQuoteExpired(Quote quote) {
        if (quote.getGarage() == null) return;

        notifyGarageStaff(quote.getGarage(), NotificationType.QUOTE_EXPIRED,
                "Devis expiré : " + quote.getQuoteNumber(),
                String.format("Le devis %s a expiré.", quote.getQuoteNumber()),
                "QUOTE", quote.getId());
    }

    // -----------------------------------------------------------------------
    // New client notification to garage
    // -----------------------------------------------------------------------

    public void notifyGarageNewClient(Client client, Garage garage) {
        if (garage == null) return;

        String clientName = client.getFirstName() + " " + client.getLastName();

        notifyGarageStaff(garage, NotificationType.NEW_CLIENT,
                "Nouveau client : " + clientName,
                String.format("Un nouveau client vient de s'inscrire : %s.", clientName),
                "CLIENT", client.getId());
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
            case NO_SHOW -> "Non présenté";
        };
    }
}
