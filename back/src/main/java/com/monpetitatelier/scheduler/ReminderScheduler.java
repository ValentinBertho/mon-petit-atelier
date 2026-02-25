package com.monpetitatelier.scheduler;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.service.NotificationTriggerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduled tasks for automated reminders:
 * - Appointment reminder J-1 (runs every day at 08:00)
 * - Quote expiration reminder at J-7, J-3, J-1 (runs every day at 09:00)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReminderScheduler {

    private final AppointmentRepository appointmentRepository;
    private final QuoteRepository quoteRepository;
    private final NotificationTriggerService notificationTriggerService;

    /**
     * Every day at 08:00 — send reminder to clients with an appointment tomorrow.
     */
    @Scheduled(cron = "0 0 8 * * *")
    public void sendAppointmentReminders() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDateTime start = tomorrow.atStartOfDay();
        LocalDateTime end = tomorrow.atTime(23, 59, 59);

        List<Appointment> tomorrowAppointments = appointmentRepository
                .findAllConfirmedOrPendingBetween(start, end);

        for (Appointment appointment : tomorrowAppointments) {
            try {
                notificationTriggerService.notifyAppointmentReminder(appointment);
            } catch (Exception e) {
                log.error("Failed to send appointment reminder for id={}", appointment.getId(), e);
            }
        }
        log.info("Sent {} appointment reminders for {}", tomorrowAppointments.size(), tomorrow);
    }

    /**
     * Every day at 09:00 — send quote expiration reminders (J-7, J-3, J-1).
     */
    @Scheduled(cron = "0 0 9 * * *")
    public void sendQuoteExpirationReminders() {
        int[] thresholds = {7, 3, 1};
        for (int daysLeft : thresholds) {
            LocalDate targetDate = LocalDate.now().plusDays(daysLeft);
            List<Quote> expiringQuotes = quoteRepository
                    .findByStatusAndValidUntil(QuoteStatus.SENT, targetDate);

            for (Quote quote : expiringQuotes) {
                try {
                    notificationTriggerService.notifyQuoteExpirationReminder(quote, daysLeft);
                } catch (Exception e) {
                    log.error("Failed to send quote expiration reminder for id={}", quote.getId(), e);
                }
            }
            log.info("Sent {} quote expiration reminders ({} days left)", expiringQuotes.size(), daysLeft);
        }
    }
}
