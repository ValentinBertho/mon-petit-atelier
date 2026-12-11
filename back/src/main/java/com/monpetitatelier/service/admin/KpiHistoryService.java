package com.monpetitatelier.service.admin;

import com.monpetitatelier.entity.AdminKpiWeekly;
import com.monpetitatelier.repository.AdminKpiWeeklyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * Historique hebdomadaire du cockpit : chaque lundi, les six indicateurs de la semaine écoulée
 * (lundi à dimanche) sont figés. Les semaines des trois derniers mois manquantes sont rattrapées
 * au même passage. Une semaine figée ne change plus.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KpiHistoryService {

    private static final DateTimeFormatter FR_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CockpitKpiService kpiService;
    private final AdminKpiWeeklyRepository repository;

    /** Dernier dimanche passé (la veille si on est lundi). */
    static LocalDate lastCompleteSunday(LocalDate today) {
        return today.minusDays(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY));
    }

    /** Fige les semaines complètes des 12 dernières semaines qui ne le sont pas encore. Renvoie le nombre de valeurs ajoutées. */
    public int freezeMissing(LocalDate today) {
        LocalDate sunday = lastCompleteSunday(today);
        LocalDate lastMonday = sunday.minusDays(6);
        if (CockpitKpiService.KEYS.stream().allMatch(k -> repository.existsByWeekStartAndKpiKey(lastMonday, k))) return 0;
        Map<String, double[]> series = kpiService.seriesAt(sunday);
        int added = 0;
        for (Map.Entry<String, double[]> e : series.entrySet()) {
            double[] values = e.getValue();
            for (int i = 0; i < values.length; i++) {
                LocalDate weekStart = lastMonday.minusWeeks(values.length - 1L - i);
                if (repository.existsByWeekStartAndKpiKey(weekStart, e.getKey())) continue;
                try {
                    repository.save(AdminKpiWeekly.builder().weekStart(weekStart).kpiKey(e.getKey())
                            .kpiValue(BigDecimal.valueOf(values[i]).setScale(2, RoundingMode.HALF_UP)).build());
                    added++;
                } catch (DataIntegrityViolationException ignored) {
                    // Figée entre-temps par un autre serveur.
                }
            }
        }
        if (added > 0) log.info("[HISTORIQUE] {} valeur(s) hebdomadaire(s) figée(s), semaine du {}", added, lastMonday);
        return added;
    }

    /** Semaines figées, de la plus ancienne à la plus récente, avec une valeur par indicateur. */
    public Map<String, Object> history() {
        try {
            freezeMissing(LocalDate.now());
        } catch (Exception e) {
            log.warn("[HISTORIQUE] Rattrapage impossible : {}", e.getMessage());
        }
        TreeMap<LocalDate, Map<String, BigDecimal>> weeks = new TreeMap<>();
        for (AdminKpiWeekly w : repository.findAllByOrderByWeekStartAsc()) {
            weeks.computeIfAbsent(w.getWeekStart(), k -> new LinkedHashMap<>()).put(w.getKpiKey(), w.getKpiValue());
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        weeks.forEach((start, values) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("weekStart", start);
            row.put("values", values);
            rows.add(row);
        });
        List<Map<String, Object>> columns = CockpitKpiService.KEYS.stream().map(k -> {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("key", k);
            c.put("label", CockpitKpiService.label(k));
            return c;
        }).toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("columns", columns);
        result.put("weeks", rows);
        return result;
    }

    /** Export CSV pour un tableur (séparateur point-virgule, décimales à la virgule). */
    @SuppressWarnings("unchecked")
    public String csv() {
        Map<String, Object> h = history();
        StringBuilder out = new StringBuilder("﻿Semaine du;Semaine au");
        for (String key : CockpitKpiService.KEYS) out.append(';').append(CockpitKpiService.label(key));
        out.append("\r\n");
        for (Map<String, Object> row : (List<Map<String, Object>>) h.get("weeks")) {
            LocalDate start = (LocalDate) row.get("weekStart");
            Map<String, BigDecimal> values = (Map<String, BigDecimal>) row.get("values");
            out.append(start.format(FR_DATE)).append(';').append(start.plusDays(6).format(FR_DATE));
            for (String key : CockpitKpiService.KEYS) {
                BigDecimal v = values.get(key);
                out.append(';');
                if (v != null) out.append(v.stripTrailingZeros().toPlainString().replace('.', ','));
            }
            out.append("\r\n");
        }
        return out.toString();
    }
}
