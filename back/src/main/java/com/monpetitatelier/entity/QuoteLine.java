package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "quote_lines")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuoteLine extends BaseEntity {

    @Column(nullable = false)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal quantity;

    @Column(name = "unit_price_ht", precision = 10, scale = 2, nullable = false)
    private BigDecimal unitPriceHt;

    @Column(name = "tva_rate", precision = 5, scale = 2, nullable = false)
    private BigDecimal tvaRate;

    @Column(name = "total_ht", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalHt;

    @Column(name = "total_ttc", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalTtc;

    @Column(name = "line_type")
    private String lineType; // PART, LABOR, OTHER

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quote_id", nullable = false)
    private Quote quote;
}
