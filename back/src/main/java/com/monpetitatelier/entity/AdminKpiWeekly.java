package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Valeur d'un indicateur du cockpit figée pour une semaine (du lundi au dimanche). */
@Entity
@Table(name = "admin_kpi_weekly", uniqueConstraints =
        @UniqueConstraint(name = "uq_admin_kpi_weekly", columnNames = {"week_start", "kpi_key"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminKpiWeekly extends BaseEntity {

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(name = "kpi_key", nullable = false, length = 40)
    private String kpiKey;

    @Column(name = "kpi_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal kpiValue;
}
