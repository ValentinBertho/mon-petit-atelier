package com.monpetitatelier.scheduler;

import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.EmailQueueStatus;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.MagicLinkType;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.UserRole;
import com.monpetitatelier.repository.*;
import com.monpetitatelier.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.monpetitatelier.config.AppProperties;
import com.monpetitatelier.exception.EmailSendException;
import org.springframework.data.domain.PageRequest;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * All automated email reminders with automation-settings toggle support.
 *
 * Schedule summary:
 *  07:55 — RDV H-2 reminder (every hour)
 *  08:00 — RDV J-1 reminder
 *  08:30 — Invoice unpaid reminders (J+3, J+7, J+14, J+30)
 *  09:00 — Quote expiration reminders (J-7, J-3, J-1)
 *  09:30 — Quote follow-up (J+2, J+5 after sent)
 *  10:00 — MOT/CT reminder
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReminderScheduler {

    private final AppointmentRepository appointmentRepository;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final VehicleRepository vehicleRepository;
    private final GarageRepository garageRepository;
    private final UserRepository userRepository;
    private final AutomationSettingsService automationSettingsService;
    private final NotificationTriggerService notificationTriggerService;
    private final EmailService emailService;
    private final SmsService smsService;
    private final MagicLinkService magicLinkService;
    private final ReminderDedupService reminderDedupService;
    private final AppProperties appPropertiesBean;
    private final EmailQueueRepository emailQueueRepository;
    private final AuditLogRepository auditLogRepository;
    private final com.monpetitatelier.repository.SlotReservationRepository slotReservationRepository;
    private final com.monpetitatelier.repository.ClientRepository clientRepository;
    private final com.monpetitatelier.service.GdprService gdprService;

    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // ── RDV J-1 (08:00) ─────────────────────────────────────────────────────
    @Scheduled(cron = "0 0 8 * * *")
    @SchedulerLock(name = "sendAppointmentRemindersJ1", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendAppointmentRemindersJ1() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDateTime start = tomorrow.atStartOfDay();
        LocalDateTime end = tomorrow.atTime(23, 59, 59);

        List<Appointment> appointments = appointmentRepository.findAllConfirmedOrPendingBetween(start, end);
        for (Appointment a : appointments) {
            try {
                AutomationSettings settings = getSettings(a.getGarage().getId());
                if (!settings.isAppointmentReminderJ1()) continue;
                if (!reminderDedupService.tryReserve("RDV_J1", "APPOINTMENT", a.getId())) continue;

                notificationTriggerService.notifyAppointmentReminder(a);

                // SMS J-1 si activé
                if (settings.isSmsEnabled() && settings.isSmsReminderJ1()
                        && a.getClient() != null && a.getClient().getPhone() != null) {
                    try {
                        String date = a.getStartTime().format(DATETIME_FMT);
                        String service = a.getService() != null ? a.getService().getName() : "Prestation";
                        String msg = String.format(
                                "Rappel RDV demain %s chez %s — %s. Tél : %s",
                                date, a.getGarage().getName(), service,
                                a.getGarage().getPhone() != null ? a.getGarage().getPhone() : "");
                        smsService.sendSms(a.getClient().getPhone(), msg);
                    } catch (Exception smsEx) {
                        log.warn("Failed SMS J-1 for appointment={}", a.getId(), smsEx);
                    }
                }
            } catch (Exception e) {
                log.error("Failed J-1 reminder for appointment={}", a.getId(), e);
            }
        }
        log.info("RDV J-1 reminders: {} appointments for {}", appointments.size(), tomorrow);
    }

    // ── RDV H-2 (every hour at :55) ─────────────────────────────────────────
    @Scheduled(cron = "0 55 * * * *")
    @SchedulerLock(name = "sendAppointmentRemindersH2", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendAppointmentRemindersH2() {
        LocalDateTime from = LocalDateTime.now().plusHours(1).plusMinutes(55);
        LocalDateTime to = LocalDateTime.now().plusHours(2).plusMinutes(5);

        List<Appointment> appointments = appointmentRepository.findConfirmedStartingBetween(from, to);
        for (Appointment a : appointments) {
            try {
                AutomationSettings settings = getSettings(a.getGarage().getId());
                if (!settings.isAppointmentReminderH2()) continue;
                if (a.getClient() == null || a.getClient().getEmail() == null) continue;
                if (!reminderDedupService.tryReserve("RDV_H2", "APPOINTMENT", a.getId())) continue;

                String cancelLink = magicLinkService.createMagicLink(
                        MagicLinkType.CANCEL_APPOINTMENT, a.getId(),
                        a.getClient(), a.getGarage(), 4);
                String date = a.getStartTime().format(DATETIME_FMT);
                String service = a.getService() != null ? a.getService().getName() : "Prestation";
                String phone = a.getGarage().getPhone();

                emailService.sendAppointmentReminderH2Email(
                        a.getClient().getEmail(),
                        a.getClient().getFirstName() != null ? a.getClient().getFirstName() : "Client",
                        a.getGarage().getName(), date, service, cancelLink, phone);
            } catch (Exception e) {
                log.error("Failed H-2 reminder for appointment={}", a.getId(), e);
            }
        }
        log.info("RDV H-2 reminders sent for {} appointments", appointments.size());
    }

    // ── Quote expiration J-7 et J-1 uniquement (09:00) ───────────────────────
    @Scheduled(cron = "0 0 9 * * *")
    @SchedulerLock(name = "sendQuoteExpirationReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendQuoteExpirationReminders() {
        int[] thresholds = {7, 1}; // J-3 supprimé : redondant entre J-7 et J-1
        for (int daysLeft : thresholds) {
            LocalDate targetDate = LocalDate.now().plusDays(daysLeft);
            List<Quote> quotes = quoteRepository.findByStatusAndValidUntil(QuoteStatus.SENT, targetDate);
            for (Quote q : quotes) {
                try {
                    AutomationSettings settings = getSettings(q.getGarage().getId());
                    if (!settings.isQuoteFollowupJ2()) continue;
                    if (!reminderDedupService.tryReserve("QUOTE_EXP_J" + daysLeft, "QUOTE", q.getId())) continue;

                    notificationTriggerService.notifyQuoteExpirationReminder(q, daysLeft);
                } catch (Exception e) {
                    log.error("Failed quote expiry reminder for quote={}", q.getId(), e);
                }
            }
        }
    }

    // ── Quote follow-up J+2 uniquement (09:30) ───────────────────────────────
    @Scheduled(cron = "0 30 9 * * *")
    @SchedulerLock(name = "sendQuoteFollowups", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendQuoteFollowups() {
        // J+5 supprimé : trop proche des rappels d'expiration J-7/J-1, effet spam
        LocalDate sentOn = LocalDate.now().minusDays(2);
        List<Quote> quotes = quoteRepository.findSentOn(sentOn);
        for (Quote q : quotes) {
            try {
                if (q.getClient() == null || q.getClient().getEmail() == null) continue;
                AutomationSettings settings = getSettings(q.getGarage().getId());
                if (!settings.isQuoteFollowupJ2()) continue;
                if (!reminderDedupService.tryReserve("QUOTE_FOLLOWUP_J2", "QUOTE", q.getId())) continue;

                String signLink = magicLinkService.createMagicLink(
                        MagicLinkType.SIGN_QUOTE, q.getId(),
                        q.getClient(), q.getGarage(), 72);
                String totalTtc = q.getTotalTtc() != null ? String.format("%.2f", q.getTotalTtc()) : "0.00";
                String validUntil = q.getValidUntil() != null ? q.getValidUntil().format(DATE_FMT) : "-";

                emailService.sendQuoteFollowupEmail(
                        q.getClient().getEmail(),
                        q.getClient().getFirstName() != null ? q.getClient().getFirstName() : "Client",
                        q.getGarage().getName(),
                        q.getQuoteNumber(), totalTtc, validUntil, signLink, 2);
            } catch (Exception e) {
                log.error("Failed quote followup J+2 for quote={}", q.getId(), e);
            }
        }
    }

    // ── Invoice unpaid reminders J+3, J+7, J+14, J+30 (08:30) ────────────────
    @Scheduled(cron = "0 30 8 * * *")
    @SchedulerLock(name = "sendInvoiceUnpaidReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendInvoiceUnpaidReminders() {
        int[] days = {3, 7, 14, 30};
        for (int d : days) {
            LocalDate sentOn = LocalDate.now().minusDays(d);
            List<Invoice> invoices = invoiceRepository.findUnpaidSentOn(sentOn);
            for (Invoice inv : invoices) {
                try {
                    if (inv.getClient() == null || inv.getClient().getEmail() == null) continue;
                    AutomationSettings settings = getSettings(inv.getGarage().getId());
                    boolean enabled = switch (d) {
                        case 3 -> settings.isInvoiceUnpaidReminderJ3();
                        case 7 -> settings.isInvoiceUnpaidReminderJ7();
                        case 14 -> settings.isInvoiceUnpaidReminderJ14();
                        case 30 -> settings.isInvoiceUnpaidReminderJ30();
                        default -> false;
                    };
                    if (!enabled) continue;
                    if (!reminderDedupService.tryReserve("INVOICE_UNPAID_J" + d, "INVOICE", inv.getId())) continue;

                    String viewLink = magicLinkService.createMagicLink(
                            MagicLinkType.VIEW_INVOICE, inv.getId(),
                            inv.getClient(), inv.getGarage(), 72);
                    String totalTtc = inv.getTotalTtc() != null ? String.format("%.2f", inv.getTotalTtc()) : "0.00";
                    String dueDate = inv.getDueDate() != null ? inv.getDueDate().format(DATE_FMT) : "-";

                    emailService.sendInvoiceUnpaidReminderEmail(
                            inv.getClient().getEmail(),
                            inv.getClient().getFirstName() != null ? inv.getClient().getFirstName() : "Client",
                            inv.getGarage().getName(),
                            inv.getInvoiceNumber(), totalTtc, dueDate, viewLink, d);
                } catch (Exception e) {
                    log.error("Failed invoice unpaid reminder J+{} for invoice={}", d, inv.getId(), e);
                }
            }
        }
    }

    // ── Maintenance / entretien périodique reminder (10:30) ──────────────────
    @Scheduled(cron = "0 30 10 * * *")
    @SchedulerLock(name = "sendMaintenanceReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendMaintenanceReminders() {
        for (int daysLeft = 1; daysLeft <= 31; daysLeft++) {
            LocalDate targetDate = LocalDate.now().plusDays(daysLeft);
            List<Vehicle> vehicles = vehicleRepository.findByNextServiceDate(targetDate);
            for (Vehicle v : vehicles) {
                try {
                    if (v.getClient() == null || v.getClient().getEmail() == null) continue;
                    if (v.getGarage() == null) continue;

                    AutomationSettings settings = getSettings(v.getGarage().getId());
                    if (!settings.isMaintenanceReminderEnabled()) continue;
                    if (settings.getMaintenanceReminderDaysBefore() != daysLeft) continue;
                    if (!reminderDedupService.tryReserve("MAINTENANCE_J" + daysLeft, "VEHICLE", v.getId())) continue;

                    String vehicleInfo = (v.getBrand() != null ? v.getBrand() + " " : "")
                            + (v.getModel() != null ? v.getModel() + " " : "")
                            + (v.getRegistrationNumber() != null ? "(" + v.getRegistrationNumber() + ")" : "");
                    String serviceDate = targetDate.format(DATE_FMT);
                    String bookingUrl = appProperties().getUrl() + "/garage/" + v.getGarage().getSlug();

                    emailService.sendMaintenanceReminderEmail(
                            v.getClient().getEmail(),
                            v.getClient().getFirstName() != null ? v.getClient().getFirstName() : "Client",
                            v.getGarage().getName(),
                            vehicleInfo, serviceDate, bookingUrl, daysLeft);
                } catch (Exception e) {
                    log.error("Failed maintenance reminder for vehicle={}", v.getId(), e);
                }
            }
        }
    }

    // ── MOT / CT reminder (10:00) ─────────────────────────────────────────────
    @Scheduled(cron = "0 0 10 * * *")
    @SchedulerLock(name = "sendMotReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendMotReminders() {
        // We send reminders configurable days before (default 30)
        // We check all garages that have MOT reminders enabled and find their "days before" setting
        // For simplicity: check vehicles with MOT date = today + X days for each garage's setting
        // Implementation: find all vehicles with nextMotDate = tomorrow..+31 days and use garage setting

        // Quick approach: iterate over vehicles due in the next 30 days
        for (int daysLeft = 1; daysLeft <= 31; daysLeft++) {
            LocalDate targetDate = LocalDate.now().plusDays(daysLeft);
            List<Vehicle> vehicles = vehicleRepository.findByNextMotDate(targetDate);
            for (Vehicle v : vehicles) {
                try {
                    if (v.getClient() == null || v.getClient().getEmail() == null) continue;
                    if (v.getGarage() == null) continue;

                    AutomationSettings settings = getSettings(v.getGarage().getId());
                    if (!settings.isMotReminderEnabled()) continue;
                    if (settings.getMotReminderDaysBefore() != daysLeft) continue;
                    if (!reminderDedupService.tryReserve("MOT_J" + daysLeft, "VEHICLE", v.getId())) continue;

                    String vehicleInfo = (v.getBrand() != null ? v.getBrand() + " " : "")
                            + (v.getModel() != null ? v.getModel() + " " : "")
                            + (v.getRegistrationNumber() != null ? "(" + v.getRegistrationNumber() + ")" : "");
                    String motDate = targetDate.format(DATE_FMT);
                    String bookingUrl = appProperties().getUrl() + "/garage/" + v.getGarage().getSlug();

                    emailService.sendMotReminderEmail(
                            v.getClient().getEmail(),
                            v.getClient().getFirstName() != null ? v.getClient().getFirstName() : "Client",
                            v.getGarage().getName(),
                            vehicleInfo, motDate, bookingUrl, daysLeft);
                } catch (Exception e) {
                    log.error("Failed MOT reminder for vehicle={}", v.getId(), e);
                }
            }
        }
    }

    // ── Weekly garage health report (Monday 08:00) ───────────────────────────
    @Scheduled(cron = "0 0 8 * * MON")
    @SchedulerLock(name = "sendWeeklyGarageHealthReports", lockAtMostFor = "PT15M", lockAtLeastFor = "PT1M")
    public void sendWeeklyGarageHealthReports() {
        LocalDate today = LocalDate.now();
        // Last Monday → last Sunday
        LocalDate lastMonday = today.minusWeeks(1).with(java.time.DayOfWeek.MONDAY);
        LocalDate lastSunday = lastMonday.plusDays(6);
        LocalDate ctWindowEnd = today.plusDays(30);
        LocalDateTime cutoff12Months = LocalDateTime.now().minusMonths(12);

        List<Garage> garages = garageRepository.findAll();
        for (Garage garage : garages) {
            try {
                if (!garage.isActive()) continue;
                List<User> owners = userRepository.findByGarageIdAndRole(garage.getId(), UserRole.GARAGE_OWNER);
                if (owners.isEmpty()) continue;
                User owner = owners.get(0);
                if (owner.getEmail() == null) continue;

                BigDecimal ca = invoiceRepository.sumTurnoverByGarageAndPeriod(garage.getId(), lastMonday, lastSunday);
                long pendingQuotes = quoteRepository.countPendingByGarageId(garage.getId());
                long upcomingCt = vehicleRepository.countByGarageIdAndNextMotDateBetween(garage.getId(), today, ctWindowEnd);
                long inactiveVehicles = vehicleRepository.countVehiclesWithoutRecentVisit(garage.getId(), cutoff12Months);

                emailService.sendWeeklyHealthReport(
                        owner.getEmail(),
                        owner.getFirstName(),
                        garage.getName(),
                        ca, pendingQuotes, upcomingCt, inactiveVehicles);

                log.info("Weekly health report sent to {} for garage={}", owner.getEmail(), garage.getId());
            } catch (Exception e) {
                log.error("Failed weekly health report for garage={}", garage.getId(), e);
            }
        }
    }

    // ── Email queue processor (every 60s) ────────────────────────────────────
    @Scheduled(fixedDelay = 60000)
    @SchedulerLock(name = "processEmailQueue", lockAtMostFor = "PT2M", lockAtLeastFor = "PT5S")
    public void processEmailQueue() {
        // Limite à 20 par run pour éviter le rate-limit Resend (5 req/s)
        List<EmailQueue> pending = emailQueueRepository.findByStatusAndAttemptsLessThan(
                EmailQueueStatus.PENDING, 3, PageRequest.of(0, 20));
        for (EmailQueue entry : pending) {
            try {
                emailService.sendRawEmail(entry.getRecipient(), entry.getSubject(), entry.getBody());
                entry.setStatus(EmailQueueStatus.SENT);
                entry.setSentAt(java.time.LocalDateTime.now());
            } catch (EmailSendException e) {
                entry.setAttempts(entry.getAttempts() + 1);
                entry.setErrorMessage(e.getMessage());
                // Erreur permanente (403, 422…) : pas la peine de réessayer
                if (e.isPermanent() || entry.getAttempts() >= 3) {
                    entry.setStatus(EmailQueueStatus.FAILED);
                    deadLetter(entry, e.getMessage());
                }
            } catch (Exception e) {
                entry.setAttempts(entry.getAttempts() + 1);
                entry.setErrorMessage(e.getMessage());
                if (entry.getAttempts() >= 3) {
                    entry.setStatus(EmailQueueStatus.FAILED);
                    deadLetter(entry, e.getMessage());
                }
            }
            emailQueueRepository.save(entry);
        }
    }

    /**
     * Dead-letter handling: an email that exhausted its retries (or hit a permanent error) is left
     * in the queue with status FAILED (visible in the garage "Journal emails") and logged at WARN so
     * it surfaces in monitoring (BetterStack/Sentry) for manual follow-up.
     */
    private void deadLetter(EmailQueue entry, String error) {
        log.warn("[EMAIL][DLQ] Email abandonné après {} tentative(s) → FAILED. dest={} sujet=\"{}\" garage={} erreur={}",
                entry.getAttempts(), entry.getRecipient(), entry.getSubject(),
                entry.getGarageId(), error);
    }

    // ── Mark overdue invoices (daily 07:00) ──────────────────────────────────
    @Scheduled(cron = "0 0 7 * * *")
    @SchedulerLock(name = "markOverdueInvoices", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    @Transactional
    public void markOverdueInvoices() {
        List<Invoice> overdueInvoices = invoiceRepository.findByStatusInAndDueDateBefore(
                List.of(InvoiceStatus.ISSUED, InvoiceStatus.PARTIALLY_PAID), LocalDate.now());
        int count = 0;
        for (Invoice invoice : overdueInvoices) {
            try {
                invoice.setStatus(InvoiceStatus.OVERDUE);
                invoiceRepository.save(invoice);
                count++;
                log.info("[FACTURE] Passée en OVERDUE {} (échéance {})", invoice.getInvoiceNumber(), invoice.getDueDate());
            } catch (Exception e) {
                log.error("[FACTURE] Erreur lors du passage en OVERDUE pour id={}: {}", invoice.getId(), e.getMessage());
            }
        }
        if (count > 0) {
            log.info("[SCHEDULER] {} facture(s) passée(s) en OVERDUE", count);
        }
    }

    // ── Quote expired notification (daily 09:00) ──────────────────────────────
    @Scheduled(cron = "0 0 9 * * *")
    @SchedulerLock(name = "notifyGarageExpiredQuotes", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void notifyGarageExpiredQuotes() {
        List<Quote> expiredQuotes = quoteRepository.findByStatusAndValidUntilBefore(
                QuoteStatus.SENT, LocalDate.now());
        for (Quote quote : expiredQuotes) {
            if (reminderDedupService.tryReserve("QUOTE_EXPIRED", "QUOTE", quote.getId())) {
                try {
                    quote.setStatus(QuoteStatus.EXPIRED);
                    quoteRepository.save(quote);
                    notificationTriggerService.notifyGarageQuoteExpired(quote);
                } catch (Exception e) {
                    log.error("Error processing expired quote {}: {}", quote.getId(), e.getMessage());
                }
            }
        }
    }

    // ── Purge logs (02:00 chaque nuit) ───────────────────────────────────────

    @Scheduled(cron = "0 0 2 * * *")
    @SchedulerLock(name = "purgeOldLogs", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    @Transactional
    public void purgeOldLogs() {
        LocalDateTime auditCutoff = LocalDateTime.now().minusDays(90);
        int auditDeleted = auditLogRepository.deleteByCreatedAtBefore(auditCutoff);

        LocalDateTime emailCutoff = LocalDateTime.now().minusDays(30);
        int emailDeleted = emailQueueRepository.deleteByStatusInAndCreatedAtBefore(emailCutoff);

        log.info("[PURGE] audit_log: {} lignes supprimées (>90j) — email_queue: {} lignes supprimées (>30j, SENT/FAILED)",
                auditDeleted, emailDeleted);
    }

    // ── RGPD data retention purge (01:30 chaque nuit) ───────────────────────
    @Scheduled(cron = "0 30 1 * * *")
    @SchedulerLock(name = "purgeExpiredClientData", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    @Transactional
    public void purgeExpiredClientData() {
        List<com.monpetitatelier.entity.Client> expired = clientRepository.findExpiredDataRetention(LocalDateTime.now());
        for (com.monpetitatelier.entity.Client client : expired) {
            try {
                gdprService.anonymizeClient(client.getId());
                log.info("[RGPD] Client {} anonymisé automatiquement (rétention expirée)", client.getId());
            } catch (Exception e) {
                log.error("[RGPD] Erreur lors de l'anonymisation du client={}: {}", client.getId(), e.getMessage());
            }
        }
        if (!expired.isEmpty()) {
            log.info("[RGPD] {} client(s) anonymisé(s) par expiration de rétention", expired.size());
        }
    }

    // ── Slot holds expirés (toutes les 10 minutes) ────────────────────────────
    @Scheduled(fixedDelay = 600000)
    @SchedulerLock(name = "cleanupExpiredSlotHolds", lockAtMostFor = "PT5M", lockAtLeastFor = "PT5S")
    @Transactional
    public void cleanupExpiredSlotHolds() {
        int deleted = slotReservationRepository.deleteExpiredReservations(LocalDateTime.now());
        if (deleted > 0) {
            log.debug("[CLEANUP] {} slot hold(s) expirés supprimés", deleted);
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private AutomationSettings getSettings(java.util.UUID garageId) {
        return automationSettingsService.getOrCreateForGarage(garageId);
    }

    private AppProperties appProperties() {
        return appPropertiesBean;
    }
}
