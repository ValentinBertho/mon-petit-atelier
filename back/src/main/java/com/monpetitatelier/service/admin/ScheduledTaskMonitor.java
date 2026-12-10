package com.monpetitatelier.service.admin;

import org.springframework.scheduling.support.CronExpression;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Dit si une tâche planifiée est passée quand elle le devait, d'après la date de son dernier
 * passage (gardée par ShedLock). Une tâche dont l'heure est tombée pendant que le serveur était
 * arrêté (déploiement) n'est pas « en retard » : Spring ne rattrape pas un passage manqué, elle
 * repassera à l'heure suivante.
 */
public final class ScheduledTaskMonitor {

    /** Marge laissée à une tâche pour démarrer après son heure. */
    static final Duration GRACE = Duration.ofMinutes(15);
    /** Tolérance d'horloge entre la base (qui date le passage) et le serveur. */
    private static final Duration CLOCK_TOLERANCE = Duration.ofMinutes(2);

    public enum State { ON_TIME, LATE, WAITING }

    public record Task(String lockName, String label, String cron, Duration fixedDelay) {
        public static Task cron(String lockName, String label, String cron) {
            return new Task(lockName, label, cron, null);
        }
        public static Task every(String lockName, String label, Duration delay) {
            return new Task(lockName, label, null, delay);
        }
    }

    public record Result(Task task, State state, Instant lastRun, Instant expectedRun) {}

    private ScheduledTaskMonitor() {}

    public static Result evaluate(Task task, Instant lastRun, Instant now, Instant appStartedAt, ZoneId zone) {
        if (task.fixedDelay() != null) {
            Duration window = task.fixedDelay().multipliedBy(3).plus(CLOCK_TOLERANCE);
            Instant expected = now.minus(window);
            if (appStartedAt.isAfter(expected)) {
                return new Result(task, lastRun == null ? State.WAITING : State.ON_TIME, lastRun, null);
            }
            boolean late = lastRun == null || lastRun.isBefore(expected);
            return new Result(task, late ? State.LATE : State.ON_TIME, lastRun, expected);
        }
        Instant expected = previousFire(task.cron(), now.minus(GRACE), zone);
        if (expected == null || expected.isBefore(appStartedAt)) {
            return new Result(task, lastRun == null ? State.WAITING : State.ON_TIME, lastRun, expected);
        }
        boolean late = lastRun == null || lastRun.isBefore(expected.minus(CLOCK_TOLERANCE));
        return new Result(task, late ? State.LATE : State.ON_TIME, lastRun, expected);
    }

    /** Dernière heure de passage prévue au plus tard à {@code before} (sur les 8 derniers jours). */
    static Instant previousFire(String cron, Instant before, ZoneId zone) {
        CronExpression expression = CronExpression.parse(cron);
        ZonedDateTime limit = before.atZone(zone);
        ZonedDateTime cursor = limit.minusDays(8);
        ZonedDateTime previous = null;
        while (true) {
            ZonedDateTime next = expression.next(cursor);
            if (next == null || next.isAfter(limit)) break;
            previous = next;
            cursor = next;
        }
        return previous == null ? null : previous.toInstant();
    }
}
