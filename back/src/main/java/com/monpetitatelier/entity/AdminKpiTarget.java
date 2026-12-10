package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Cible réglée par l'admin pour un indicateur du cockpit. */
@Entity
@Table(name = "admin_kpi_targets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminKpiTarget extends BaseEntity {

    @Column(name = "kpi_key", nullable = false, unique = true, length = 40)
    private String kpiKey;

    @Column(name = "target_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal targetValue;

    @Column(name = "updated_by")
    private String updatedBy;
}
