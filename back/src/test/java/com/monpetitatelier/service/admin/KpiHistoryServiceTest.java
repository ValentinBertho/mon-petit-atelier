package com.monpetitatelier.service.admin;

import com.monpetitatelier.entity.AdminKpiWeekly;
import com.monpetitatelier.repository.AdminKpiWeeklyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Historique hebdomadaire : figé une fois, jamais en double, exportable dans un tableur. */
class KpiHistoryServiceTest {

    private final List<AdminKpiWeekly> stored = new ArrayList<>();
    private CockpitKpiService kpis;
    private KpiHistoryService service;

    @BeforeEach
    void setUp() {
        kpis = mock(CockpitKpiService.class);
        AdminKpiWeeklyRepository repo = mock(AdminKpiWeeklyRepository.class);
        when(repo.existsByWeekStartAndKpiKey(any(), any())).thenAnswer(i -> stored.stream().anyMatch(w ->
                w.getWeekStart().equals(i.getArgument(0)) && w.getKpiKey().equals(i.getArgument(1))));
        when(repo.save(any())).thenAnswer(i -> { stored.add(i.getArgument(0)); return i.getArgument(0); });
        when(repo.findAllByOrderByWeekStartAsc()).thenAnswer(i -> stored.stream()
                .sorted(Comparator.comparing(AdminKpiWeekly::getWeekStart)).toList());
        Map<String, double[]> series = new LinkedHashMap<>();
        for (String key : CockpitKpiService.KEYS) {
            double[] v = new double[12];
            v[11] = key.equals("invoices_issued") ? 1234.5 : 3;
            series.put(key, v);
        }
        when(kpis.seriesAt(any())).thenReturn(series);
        service = new KpiHistoryService(kpis, repo);
    }

    @Test
    @DisplayName("Douze semaines figées au premier passage, rien de plus au second")
    void freezeOnce() {
        LocalDate monday = LocalDate.of(2026, 12, 7);
        int added = service.freezeMissing(monday);
        assertThat(added).isEqualTo(12 * CockpitKpiService.KEYS.size());
        assertThat(service.freezeMissing(monday)).isZero();
        verify(kpis, times(1)).seriesAt(LocalDate.of(2026, 12, 6));
        assertThat(stored).extracting(AdminKpiWeekly::getWeekStart).contains(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 9, 14));
    }

    @Test
    @DisplayName("CSV : point-virgule, décimales à la virgule, dates françaises")
    void csv() {
        service.freezeMissing(LocalDate.now());
        String csv = service.csv();
        String[] lines = csv.split("\r\n");
        assertThat(lines[0]).startsWith("﻿Semaine du;Semaine au;");
        assertThat(lines).hasSize(13);
        assertThat(lines[12]).contains("1234,5").matches("\\d{2}/\\d{2}/\\d{4};\\d{2}/\\d{2}/\\d{4};.*");
    }
}
