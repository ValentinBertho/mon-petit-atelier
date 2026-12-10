package com.monpetitatelier.service.admin;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Découpe des valeurs journalières en semaines glissantes : la semaine 0 est faite des 7 derniers
 * jours (aujourd'hui compris), la semaine 1 des 7 jours d'avant, etc. Le tableau rendu va de la
 * plus ancienne à la plus récente.
 */
public final class WeeklySeries {

    public static final int WEEKS = 12;

    private WeeklySeries() {}

    /** Premier jour couvert par la série (inclus). */
    public static LocalDate firstDay(LocalDate today) {
        return today.minusDays(WEEKS * 7L - 1);
    }

    /** Rang de la semaine d'un jour (0 = la plus récente), ou -1 s'il sort de la série. */
    public static int weekIndex(LocalDate today, LocalDate day) {
        long daysAgo = ChronoUnit.DAYS.between(day, today);
        if (daysAgo < 0 || daysAgo >= WEEKS * 7L) return -1;
        return (int) (daysAgo / 7);
    }

    /** Somme des valeurs par semaine. */
    public static double[] sum(LocalDate today, Map<LocalDate, ? extends Number> perDay) {
        double[] series = new double[WEEKS];
        perDay.forEach((day, value) -> {
            int week = weekIndex(today, day);
            if (week >= 0 && value != null) series[WEEKS - 1 - week] += value.doubleValue();
        });
        return series;
    }

    /** Nombre d'ateliers distincts par semaine, à partir de couples (jour, atelier). */
    public static double[] distinct(LocalDate today, Collection<DayGarage> rows, Set<UUID> excluded) {
        List<Set<UUID>> perWeek = new java.util.ArrayList<>();
        for (int i = 0; i < WEEKS; i++) perWeek.add(new HashSet<>());
        for (DayGarage row : rows) {
            if (row.garageId() == null || excluded.contains(row.garageId())) continue;
            int week = weekIndex(today, row.day());
            if (week >= 0) perWeek.get(WEEKS - 1 - week).add(row.garageId());
        }
        double[] series = new double[WEEKS];
        for (int i = 0; i < WEEKS; i++) series[i] = perWeek.get(i).size();
        return series;
    }

    public record DayGarage(LocalDate day, UUID garageId) {}
}
