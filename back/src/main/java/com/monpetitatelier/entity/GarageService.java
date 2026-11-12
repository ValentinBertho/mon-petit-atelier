package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.ServiceCategory;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "garage_services")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GarageService extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Column(name = "estimated_price", precision = 10, scale = 2)
    private BigDecimal estimatedPrice;

    @Column(nullable = false)
    private boolean active = true;

    /** Catégorie commune à tous les ateliers, facultative : le nom de la prestation reste libre. */
    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 40)
    private ServiceCategory category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;
}
