package com.monpetitatelier.service.admin;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Calculs du lot « Croissance » : actif à 30 jours, versions, semaine figée. */
class GrowthCalculationsTest {

    @Test
    @DisplayName("Actif à 30 jours : une activité dans la dernière semaine du premier mois")
    void activeAt30Days() {
        LocalDateTime opened = LocalDateTime.of(2026, 10, 1, 9, 0);
        assertThat(GrowthService.activeAt30Days(opened, Set.of(LocalDate.of(2026, 10, 28)))).isTrue();
        assertThat(GrowthService.activeAt30Days(opened, Set.of(LocalDate.of(2026, 10, 31)))).isTrue();
        assertThat(GrowthService.activeAt30Days(opened, Set.of(LocalDate.of(2026, 10, 2)))).isFalse();
        assertThat(GrowthService.activeAt30Days(opened, Set.of(LocalDate.of(2026, 11, 15)))).isFalse();
        assertThat(GrowthService.activeAt30Days(opened, Set.of())).isFalse();
    }

    @Test
    @DisplayName("Versions : format contrôlé, comparaison numérique et non alphabétique")
    void versions() {
        assertThat(AppVersionRecorder.isValid("1.101.0")).isTrue();
        assertThat(AppVersionRecorder.isValid("1.101")).isFalse();
        assertThat(AppVersionRecorder.isValid("1.2.3-beta")).isFalse();
        assertThat(AppVersionRecorder.isValid(null)).isFalse();
        assertThat(AppVersionRecorder.compare("1.99.0", "1.101.0")).isNegative();
        assertThat(AppVersionRecorder.compare("1.101.0", "1.101.0")).isZero();
        assertThat(AppVersionRecorder.compare("2.0.0", "1.200.9")).isPositive();
    }

    @Test
    @DisplayName("La semaine figée le lundi est celle qui s'est terminée la veille")
    void lastCompleteSunday() {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        assertThat(monday.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(KpiHistoryService.lastCompleteSunday(monday)).isEqualTo(LocalDate.of(2026, 12, 6));
        assertThat(KpiHistoryService.lastCompleteSunday(LocalDate.of(2026, 12, 11))).isEqualTo(LocalDate.of(2026, 12, 6));
        assertThat(KpiHistoryService.lastCompleteSunday(LocalDate.of(2026, 12, 6))).isEqualTo(LocalDate.of(2026, 11, 29));
    }
}
