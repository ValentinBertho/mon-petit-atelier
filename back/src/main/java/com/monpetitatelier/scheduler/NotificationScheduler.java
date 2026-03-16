package com.monpetitatelier.scheduler;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Scheduled tasks for automated client notifications:
 *  - Appointment reminder (J-1)  → daily at 09:00
 *  - Quote expiration reminder   → daily at 08:00 (3 days and 1 day before)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationScheduler {

    private final AppointmentRepository appointmentRepository;
    private final QuoteRepository quoteRepository;
    private final EmailService emailService;

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm");
    private static final DateTimeFormatter DATE_ONLY =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * Send J-1 appointment reminders every day at 09:00.
     */
    @Scheduled(cron = "0 0 9 * * *")
    @Transactional(readOnly = true)
    public void sendAppointmentReminders() {
        LocalDateTime tomorrowStart = LocalDate.now().plusDays(1).atStartOfDay();
        LocalDateTime tomorrowEnd   = tomorrowStart.plusDays(1);

        List<Appointment> appointments = appointmentRepository
                .findByGarageIdAndStartTimeBetween(null, tomorrowStart, tomorrowEnd)
                .stream()
                .filter(a -> a.getStatus() == AppointmentStatus.CONFIRMED
                          || a.getStatus() == AppointmentStatus.PENDING)
                .filter(a -> a.getClient() != null && a.getClient().getEmail() != null)
                .toList();

        // Use the universal query: all appointments in the window regardless of garage
        List<Appointment> allTomorrow = appointmentRepository.findAll().stream()
                .filter(a -> a.getStartTime().isAfter(tomorrowStart.minusNanos(1))
                          && a.getStartTime().isBefore(tomorrowEnd))
                .filter(a -> a.getStatus() == AppointmentStatus.CONFIRMED
                          || a.getStatus() == AppointmentStatus.PENDING)
                .filter(a -> a.getClient() != null
                          && a.getClient().getEmail() != null
                          && !a.getClient().getEmail().isBlank())
                .toList();

        log.info("[SCHEDULER] Sending appointment reminders for {} appointments tomorrow", allTomorrow.size());

        for (Appointment a : allTomorrow) {
            try {
                Client client = a.getClient();
                String garageName = a.getGarage() != null ? a.getGarage().getName() : "votre garage";
                String serviceName = a.getService() != null ? a.getService().getName() : "prestation";
                String formattedDate = a.getStartTime().format(DATE_FMT);
                emailService.sendAppointmentReminderEmail(
                        client.getEmail(), client.getFirstName(),
                        garageName, formattedDate, serviceName);
            } catch (Exception e) {
                log.error("[SCHEDULER] Failed to send reminder for appointment {}: {}", a.getId(), e.getMessage());
            }
        }
    }

    /**
     * Send quote expiration reminders every day at 08:00.
     * Notifies clients whose quote expires in 3 days or 1 day.
     */
    @Scheduled(cron = "0 0 8 * * *")
    @Transactional(readOnly = true)
    public void sendQuoteExpirationReminders() {
        LocalDate today = LocalDate.now();

        List<Integer> daysAhead = List.of(3, 1);

        for (int days : daysAhead) {
            LocalDate targetDate = today.plusDays(days);

            List<Quote> expiringQuotes = quoteRepository.findAll().stream()
                    .filter(q -> q.getStatus() == QuoteStatus.SENT)
                    .filter(q -> q.getValidUntil() != null
                              && q.getValidUntil().equals(targetDate))
                    .filter(q -> q.getClient() != null
                              && q.getClient().getEmail() != null
                              && !q.getClient().getEmail().isBlank())
                    .toList();

            log.info("[SCHEDULER] Sending quote expiration reminders ({}d): {} quotes", days, expiringQuotes.size());

            for (Quote q : expiringQuotes) {
                try {
                    Client client = q.getClient();
                    String garageName = q.getGarage() != null ? q.getGarage().getName() : "votre garage";
                    String totalTtc   = q.getTotalTtc() != null ? q.getTotalTtc().toPlainString() : "—";
                    String expiryDate = q.getValidUntil().format(DATE_ONLY);
                    emailService.sendQuoteExpirationReminderEmail(
                            client.getEmail(), client.getFirstName(), garageName,
                            q.getQuoteNumber(), totalTtc, expiryDate, days);
                } catch (Exception e) {
                    log.error("[SCHEDULER] Failed to send quote reminder for quote {}: {}", q.getId(), e.getMessage());
                }
            }
        }
    }
}
