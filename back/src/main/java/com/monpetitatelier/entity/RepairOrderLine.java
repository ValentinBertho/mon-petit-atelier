package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "repair_order_lines")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RepairOrderLine extends BaseEntity {

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    @Column(name = "unit_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "tva_rate", precision = 5, scale = 2, nullable = false)
    private BigDecimal tvaRate;

    @Column(name = "total_ht", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalHt;

    @Column(name = "total_ttc", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalTtc;

    @Column(name = "total_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalPrice;

    @Column(name = "line_type", nullable = false)
    private String lineType; // PART, LABOR, OTHER

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repair_order_id", nullable = false)
    private RepairOrder repairOrder;
}
