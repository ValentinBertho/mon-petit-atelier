package com.monpetitatelier.scheduler;

import com.monpetitatelier.util.LogMask;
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
import org.springframework.transaction.support.TransactionTemplate;
import com.monpetitatelier.service.admin.ServerErrorRecorder;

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
    private final com.monpetitatelier.service.SlotReservationService slotReservationService;
    private final com.monpetitatelier.repository.ClientRepository clientRepository;
    private final com.monpetitatelier.service.GdprService gdprService;
    private final com.monpetitatelier.repository.ServerErrorRepository serverErrorRepository;
    private final com.monpetitatelier.repository.StaffActivityDayRepository staffActivityDayRepository;
    private final com.monpetitatelier.repository.UserFeedbackRepository userFeedbackRepository;
    private final com.monpetitatelier.repository.NpsResponseRepository npsResponseRepository;
    private final com.monpetitatelier.repository.DemoTrialRepository demoTrialRepository;
    private final com.monpetitatelier.service.cash.CashJournalPurge cashJournalPurge;
    private final com.monpetitatelier.service.admin.ServerErrorRecorder serverErrorRecorder;
    private final org.springframework.transaction.PlatformTransactionManager transactionManager;

    @org.springframework.beans.factory.annotation.Value("${app.audit.retention-years:6}")
    private int auditRetentionYears = 6;

    @org.springframework.beans.factory.annotation.Value("${app.audit.login-retention-days:365}")
    private int auditLoginRetentionDays = 365;

    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    /** Erreurs serveur du cockpit : gardées 90 jours (tendance sur 12 semaines). */
    private static final int SERVER_ERROR_RETENTION_DAYS = 90;
    /** Jours d'activité des ateliers : un peu plus d'un an, pour comparer d'une année sur l'autre. */
    private static final int STAFF_ACTIVITY_RETENTION_DAYS = 400;
    /** Retours des utilisateurs : gardés 2 ans après leur traitement. */
    private static final int FEEDBACK_RETENTION_YEARS = 2;
    /** Avis (NPS) et essais anonymes : 2 ans. */
    static final int GROWTH_RETENTION_YEARS = 2;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // ── RDV J-1 (08:00) ─────────────────────────────────────────────────────
    // Chaque relance tourne dans sa propre transaction (runInTransaction) : la tâche planifiée n'en
    // a pas, et sans elle le client, l'atelier ou le véhicule d'une fiche ne peuvent pas être lus
    // (LazyInitializationException). Un échec n'emporte pas les relances suivantes.
    @Scheduled(cron = "0 0 8 * * *")
    @SchedulerLock(name = "sendAppointmentRemindersJ1", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendAppointmentRemindersJ1() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDateTime start = tomorrow.atStartOfDay();
        LocalDateTime end = tomorrow.atTime(23, 59, 59);

        List<Appointment> appointments = appointmentRepository.findAllConfirmedOrPendingBetween(start, end);
        for (Appointment found : appointments) {
            try {
                runInTransaction(() -> {
                    Appointment a = appointmentRepository.findById(found.getId()).orElse(null);
                    if (a == null) return false;
                    AutomationSettings settings = getSettings(a.getGarage().getId());
                    if (!settings.isAppointmentReminderJ1()) return false;
                    if (!reminderDedupService.tryReserve("RDV_J1", "APPOINTMENT", a.getId())) return false;

                    notificationTriggerService.notifyAppointmentReminder(a);

                    // SMS J-1 (gating paramètres + présence du numéro centralisés dans SmsService)
                    try {
                        smsService.sendAppointmentReminderJ1(a);
                    } catch (Exception smsEx) {
                        log.warn("Failed SMS J-1 for appointment={}", a.getId(), smsEx);
                    }
                    return true;
                });
            } catch (Exception e) {
                reminderFailed("Rappel RDV la veille", "Failed J-1 reminder for appointment=" + found.getId(), e);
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
        for (Appointment found : appointments) {
            try {
                runInTransaction(() -> {
                    Appointment a = appointmentRepository.findById(found.getId()).orElse(null);
                    if (a == null) return false;
                    AutomationSettings settings = getSettings(a.getGarage().getId());
                    if (!settings.isAppointmentReminderH2()) return false;
                    if (a.getClient() == null || !emailService.canEmailClient(a.getClient())) return false;
                    if (!reminderDedupService.tryReserve("RDV_H2", "APPOINTMENT", a.getId())) return false;

                    String cancelLink = magicLinkService.createMagicLink(
                            MagicLinkType.CANCEL_APPOINTMENT, a.getId(),
                            a.getClient(), a.getGarage(), 4);
                    String date = a.getStartTime().format(DATETIME_FMT);
                    String service = a.getService() != null ? a.getService().getName() : "Prestation";
                    String phone = a.getGarage().getPhone();

                    emailService.sendAppointmentReminderH2Email(
                            a.getClient().getEmail(),
                            a.getClient().getFirstName() != null ? a.getClient().getFirstName() : "Client",
                            a.getGarage().getName(), date, service, cancelLink, phone,
                            emailService.buildUnsubscribeLink(a.getClient(), appProperties().getUrl()));
                    return true;
                });
            } catch (Exception e) {
                reminderFailed("Rappel RDV 2 h avant", "Failed H-2 reminder for appointment=" + found.getId(), e);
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
            for (Quote found : quotes) {
                try {
                    runInTransaction(() -> {
                        Quote q = quoteRepository.findById(found.getId()).orElse(null);
                        if (q == null) return false;
                        AutomationSettings settings = getSettings(q.getGarage().getId());
                        if (!settings.isQuoteFollowupJ2()) return false;
                        if (!reminderDedupService.tryReserve("QUOTE_EXP_J" + daysLeft, "QUOTE", q.getId())) return false;

                        notificationTriggerService.notifyQuoteExpirationReminder(q, daysLeft);
                        return true;
                    });
                } catch (Exception e) {
                    reminderFailed("Rappel expiration de devis", "Failed quote expiry reminder for quote=" + found.getId(), e);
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
        for (Quote found : quotes) {
            try {
                runInTransaction(() -> {
                    Quote q = quoteRepository.findById(found.getId()).orElse(null);
                    if (q == null) return false;
                    if (q.getClient() == null || !emailService.canEmailClient(q.getClient())) return false;
                    AutomationSettings settings = getSettings(q.getGarage().getId());
                    if (!settings.isQuoteFollowupJ2()) return false;
                    if (!reminderDedupService.tryReserve("QUOTE_FOLLOWUP_J2", "QUOTE", q.getId())) return false;

                    String signLink = magicLinkService.createMagicLink(
                            MagicLinkType.SIGN_QUOTE, q.getId(),
                            q.getClient(), q.getGarage(), 72);
                    String totalTtc = q.getTotalTtc() != null ? String.format("%.2f", q.getTotalTtc()) : "0.00";
                    String validUntil = q.getValidUntil() != null ? q.getValidUntil().format(DATE_FMT) : "-";

                    emailService.sendQuoteFollowupEmail(
                            q.getClient().getEmail(),
                            q.getClient().getFirstName() != null ? q.getClient().getFirstName() : "Client",
                            q.getGarage().getName(),
                            q.getQuoteNumber(), totalTtc, validUntil, signLink, 2,
                            emailService.buildUnsubscribeLink(q.getClient(), appProperties().getUrl()));
                    return true;
                });
            } catch (Exception e) {
                reminderFailed("Relance de devis J+2", "Failed quote followup J+2 for quote=" + found.getId(), e);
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
            for (Invoice found : invoices) {
                try {
                    runInTransaction(() -> {
                        Invoice inv = invoiceRepository.findById(found.getId()).orElse(null);
                        if (inv == null) return false;
                        if (inv.getClient() == null || !emailService.canEmailClient(inv.getClient())) return false;
                        AutomationSettings settings = getSettings(inv.getGarage().getId());
                        boolean enabled = switch (d) {
                            case 3 -> settings.isInvoiceUnpaidReminderJ3();
                            case 7 -> settings.isInvoiceUnpaidReminderJ7();
                            case 14 -> settings.isInvoiceUnpaidReminderJ14();
                            case 30 -> settings.isInvoiceUnpaidReminderJ30();
                            default -> false;
                        };
                        if (!enabled) return false;
                        if (!reminderDedupService.tryReserve("INVOICE_UNPAID_J" + d, "INVOICE", inv.getId())) return false;

                        String viewLink = magicLinkService.createMagicLink(
                                MagicLinkType.VIEW_INVOICE, inv.getId(),
                                inv.getClient(), inv.getGarage(), 72);
                        String totalTtc = inv.getTotalTtc() != null ? String.format("%.2f", inv.getTotalTtc()) : "0.00";
                        String dueDate = inv.getDueDate() != null ? inv.getDueDate().format(DATE_FMT) : "-";

                        emailService.sendInvoiceUnpaidReminderEmail(
                                inv.getClient().getEmail(),
                                inv.getClient().getFirstName() != null ? inv.getClient().getFirstName() : "Client",
                                inv.getGarage().getName(),
                                inv.getInvoiceNumber(), totalTtc, dueDate, viewLink, d,
                                emailService.buildUnsubscribeLink(inv.getClient(), appProperties().getUrl()));
                        return true;
                    });
                } catch (Exception e) {
                    reminderFailed("Relance d'impayé", "Failed invoice unpaid reminder J+" + d + " for invoice=" + found.getId(), e);
                }
            }
        }
    }

    /**
     * Fenêtre maximale de recherche des échéances CT / révision, en jours.
     *
     * <p>On balaie large puis on filtre avec le réglage de chaque garage : le nombre de jours de
     * préavis est propre à l'atelier, il n'est pas connu au moment de la requête.
     */
    private static final int DUE_DATE_WINDOW_DAYS = 90;

    // ── Maintenance / entretien périodique reminder (10:30) ──────────────────
    @Scheduled(cron = "0 30 10 * * *")
    @SchedulerLock(name = "sendMaintenanceReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendMaintenanceReminders() {
        LocalDate today = LocalDate.now();
        List<Vehicle> vehicles = vehicleRepository.findByNextServiceDateBetween(today, today.plusDays(DUE_DATE_WINDOW_DAYS));
        int sent = 0;
        for (Vehicle found : vehicles) {
            try {
                boolean done = runInTransaction(() -> {
                    Vehicle v = vehicleRepository.findById(found.getId()).orElse(null);
                    if (v == null || v.getGarage() == null || v.getClient() == null) return false;
                    if (!emailService.canEmailClient(v.getClient())) return false;

                    AutomationSettings settings = getSettings(v.getGarage().getId());
                    if (!settings.isMaintenanceReminderEnabled()) return false;

                    long daysLeft = java.time.temporal.ChronoUnit.DAYS.between(today, v.getNextServiceDate());
                    if (daysLeft > settings.getMaintenanceReminderDaysBefore()) return false;

                    // Clé sur la date d'échéance, pas sur le nombre de jours restants : un rappel par
                    // véhicule et par échéance. Quand le garage repositionne la date après la révision,
                    // la clé change et un nouveau cycle de rappel redevient possible.
                    if (!reminderDedupService.tryReserve("MAINTENANCE_" + v.getNextServiceDate(), "VEHICLE", v.getId())) return false;

                    emailService.sendMaintenanceReminderEmail(
                            v.getClient().getEmail(),
                            v.getClient().getFirstName() != null ? v.getClient().getFirstName() : "Client",
                            v.getGarage().getName(),
                            describeVehicle(v),
                            v.getNextServiceDate().format(DATE_FMT),
                            appProperties().getUrl() + "/garage/" + v.getGarage().getSlug(),
                            (int) daysLeft,
                            emailService.buildUnsubscribeLink(v.getClient(), appProperties().getUrl()),
                            v.isCycle());
                    return true;
                });
                if (done) sent++;
            } catch (Exception e) {
                reminderFailed("Rappel d'entretien", "Failed maintenance reminder for vehicle=" + found.getId(), e);
            }
        }
        log.info("Rappels entretien : {} envoyé(s) sur {} véhicule(s) à échéance sous {} j",
                sent, vehicles.size(), DUE_DATE_WINDOW_DAYS);
    }

    // ── MOT / CT reminder (10:00) ─────────────────────────────────────────────
    @Scheduled(cron = "0 0 10 * * *")
    @SchedulerLock(name = "sendMotReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void sendMotReminders() {
        LocalDate today = LocalDate.now();
        List<Vehicle> vehicles = vehicleRepository.findByNextMotDateBetween(today, today.plusDays(DUE_DATE_WINDOW_DAYS));
        int sent = 0;
        for (Vehicle found : vehicles) {
            try {
                boolean done = runInTransaction(() -> {
                    Vehicle v = vehicleRepository.findById(found.getId()).orElse(null);
                    if (v == null || v.getGarage() == null || v.getClient() == null) return false;
                    // Un vélo ne passe pas de contrôle technique : une date restée d'un ancien type ne relance personne.
                    if (v.isCycle()) return false;
                    if (!emailService.canEmailClient(v.getClient())) return false;

                    AutomationSettings settings = getSettings(v.getGarage().getId());
                    if (!settings.isMotReminderEnabled()) return false;

                    long daysLeft = java.time.temporal.ChronoUnit.DAYS.between(today, v.getNextMotDate());
                    if (daysLeft > settings.getMotReminderDaysBefore()) return false;

                    if (!reminderDedupService.tryReserve("MOT_" + v.getNextMotDate(), "VEHICLE", v.getId())) return false;

                    emailService.sendMotReminderEmail(
                            v.getClient().getEmail(),
                            v.getClient().getFirstName() != null ? v.getClient().getFirstName() : "Client",
                            v.getGarage().getName(),
                            describeVehicle(v),
                            v.getNextMotDate().format(DATE_FMT),
                            appProperties().getUrl() + "/garage/" + v.getGarage().getSlug(),
                            (int) daysLeft,
                            emailService.buildUnsubscribeLink(v.getClient(), appProperties().getUrl()));
                    return true;
                });
                if (done) sent++;
            } catch (Exception e) {
                reminderFailed("Rappel de contrôle technique", "Failed MOT reminder for vehicle=" + found.getId(), e);
            }
        }
        log.info("Rappels CT : {} envoyé(s) sur {} véhicule(s) à échéance sous {} j",
                sent, vehicles.size(), DUE_DATE_WINDOW_DAYS);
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

                log.info("Weekly health report sent to {} for garage={}", LogMask.email(owner.getEmail()), garage.getId());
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
                entry.getAttempts(), LogMask.email(entry.getRecipient()), entry.getSubject(),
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
                    runInTransaction(() -> {
                        Quote q = quoteRepository.findById(quote.getId()).orElse(null);
                        if (q == null || q.getStatus() != QuoteStatus.SENT) return false;
                        q.setStatus(QuoteStatus.EXPIRED);
                        quoteRepository.save(q);
                        notificationTriggerService.notifyGarageQuoteExpired(q);
                        return true;
                    });
                } catch (Exception e) {
                    reminderFailed("Devis expirés", "Error processing expired quote " + quote.getId(), e);
                }
            }
        }
    }

    // ── Purge logs (02:00 chaque nuit) ───────────────────────────────────────

    @Scheduled(cron = "0 0 2 * * *")
    @SchedulerLock(name = "purgeOldLogs", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    @Transactional
    public void purgeOldLogs() {
        LocalDateTime now = LocalDateTime.now();
        int loginDeleted = auditLogRepository.deleteByActionPrefixAndCreatedAtBefore(
                "AUTH:", now.minusDays(auditLoginRetentionDays));
        int auditDeleted = auditLogRepository.deleteByCreatedAtBefore(now.minusYears(auditRetentionYears));

        LocalDateTime emailCutoff = now.minusDays(30);
        int emailDeleted = emailQueueRepository.deleteByStatusInAndCreatedAtBefore(emailCutoff);
        int errorsDeleted = serverErrorRepository.deleteByCreatedAtBefore(now.minusDays(SERVER_ERROR_RETENTION_DAYS));
        int activityDeleted = staffActivityDayRepository.deleteByActivityDayBefore(
                now.toLocalDate().minusDays(STAFF_ACTIVITY_RETENTION_DAYS));
        int feedbackDeleted = userFeedbackRepository.purgeHandledBefore(now.minusYears(FEEDBACK_RETENTION_YEARS));
        int npsDeleted = npsResponseRepository.deleteByCreatedAtBefore(now.minusYears(GROWTH_RETENTION_YEARS));
        int trialsDeleted = demoTrialRepository.deleteByCreatedAtBefore(now.minusYears(GROWTH_RETENTION_YEARS));
        int cashDeleted = cashJournalPurge.purgeDeletedGarages(now.toLocalDate());
        if (cashDeleted > 0) log.info("[PURGE] cash_records d'ateliers supprimés : {} lignes", cashDeleted);
        log.info("[PURGE] nps_responses : {} lignes, demo_trials : {} lignes (>{} ans)",
                npsDeleted, trialsDeleted, GROWTH_RETENTION_YEARS);
        log.info("[PURGE] server_errors : {} lignes (>{} j) — staff_activity_days : {} lignes (>{} j) — "
                        + "user_feedback traités : {} lignes (>{} ans)",
                errorsDeleted, SERVER_ERROR_RETENTION_DAYS, activityDeleted, STAFF_ACTIVITY_RETENTION_DAYS,
                feedbackDeleted, FEEDBACK_RETENTION_YEARS);

        log.info("[PURGE] audit_log: {} connexions (>{} j) et {} autres entrées (>{} ans) supprimées — "
                        + "email_queue: {} lignes supprimées (>30j, SENT/FAILED)",
                loginDeleted, auditLoginRetentionDays, auditDeleted, auditRetentionYears, emailDeleted);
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
        slotReservationService.cleanExpiredReservations();
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /**
     * Exécute une relance dans sa propre transaction et renvoie vrai si elle est partie. Une
     * exception annule la transaction et remonte à l'appelant, qui la note sans arrêter la boucle.
     */
    private boolean runInTransaction(java.util.function.Supplier<Boolean> work) {
        Boolean done = new TransactionTemplate(transactionManager).execute(status -> work.get());
        return Boolean.TRUE.equals(done);
    }

    /**
     * Une relance en échec : journalisée, et comptée comme erreur serveur pour que le cockpit et
     * l'alerte e-mail de l'équipe la voient (avant, ces échecs ne se lisaient que dans les journaux).
     */
    private void reminderFailed(String task, String message, Exception e) {
        log.error(message, e);
        serverErrorRecorder.record(0, ServerErrorRecorder.TASK_METHOD, task, e, null);
    }

    private AutomationSettings getSettings(java.util.UUID garageId) {
        return automationSettingsService.getOrCreateForGarage(garageId);
    }

    /** « Marque Modèle (AA-123-BB) » — l'immatriculation est omise si elle est illisible. */
    private String describeVehicle(Vehicle v) {
        String label = v.getDisplayLabel();
        return label != null ? label : "votre véhicule";
    }

    private AppProperties appProperties() {
        return appPropertiesBean;
    }
}
