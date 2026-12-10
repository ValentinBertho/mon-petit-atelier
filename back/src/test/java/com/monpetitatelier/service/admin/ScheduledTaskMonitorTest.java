package com.monpetitatelier.service.admin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.*;

import static com.monpetitatelier.service.admin.ScheduledTaskMonitor.State.*;
import static org.assertj.core.api.Assertions.assertThat;

class ScheduledTaskMonitorTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final ScheduledTaskMonitor.Task DAILY_8H =
            ScheduledTaskMonitor.Task.cron("sendAppointmentRemindersJ1", "Rappels", "0 0 8 * * *");
    private static final ScheduledTaskMonitor.Task EVERY_MINUTE =
            ScheduledTaskMonitor.Task.every("processEmailQueue", "File", Duration.ofMinutes(1));

    private static Instant paris(int day, int hour, int minute) {
        return ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, PARIS).toInstant();
    }

    @Test
    @DisplayName("Passée à 8 h : à l'heure")
    void ranOnTime() {
        var r = ScheduledTaskMonitor.evaluate(DAILY_8H, paris(10, 8, 0), paris(10, 12, 0), paris(1, 0, 0), PARIS);
        assertThat(r.state()).isEqualTo(ON_TIME);
    }

    @Test
    @DisplayName("Dernier passage la veille alors que le serveur tournait à 8 h : en retard")
    void missedRun() {
        var r = ScheduledTaskMonitor.evaluate(DAILY_8H, paris(9, 8, 0), paris(10, 12, 0), paris(1, 0, 0), PARIS);
        assertThat(r.state()).isEqualTo(LATE);
        assertThat(r.expectedRun()).isEqualTo(paris(10, 8, 0));
    }

    @Test
    @DisplayName("Serveur redémarré après 8 h : pas de retard, la tâche repassera demain")
    void restartedAfterTheRun() {
        var r = ScheduledTaskMonitor.evaluate(DAILY_8H, paris(9, 8, 0), paris(10, 12, 0), paris(10, 9, 0), PARIS);
        assertThat(r.state()).isEqualTo(ON_TIME);
    }

    @Test
    @DisplayName("Juste après l'heure prévue, la tâche a encore un quart d'heure pour passer")
    void graceAfterTheScheduledTime() {
        var r = ScheduledTaskMonitor.evaluate(DAILY_8H, paris(9, 8, 0), paris(10, 8, 10), paris(1, 0, 0), PARIS);
        assertThat(r.state()).isEqualTo(ON_TIME);
    }

    @Test
    @DisplayName("Tâche à la minute : en retard après trois intervalles sans passage, jamais au démarrage")
    void fixedDelay() {
        Instant now = paris(10, 12, 0);
        assertThat(ScheduledTaskMonitor.evaluate(EVERY_MINUTE, now.minusSeconds(30), now, paris(1, 0, 0), PARIS).state())
                .isEqualTo(ON_TIME);
        assertThat(ScheduledTaskMonitor.evaluate(EVERY_MINUTE, now.minusSeconds(600), now, paris(1, 0, 0), PARIS).state())
                .isEqualTo(LATE);
        assertThat(ScheduledTaskMonitor.evaluate(EVERY_MINUTE, null, now, now.minusSeconds(60), PARIS).state())
                .isEqualTo(WAITING);
    }
}
