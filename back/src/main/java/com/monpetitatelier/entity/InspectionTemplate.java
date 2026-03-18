package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.InspectionItemCategory;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "inspection_templates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InspectionTemplate extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private InspectionItemCategory category;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(name = "sort_order")
    @Builder.Default
    private int sortOrder = 0;
}
