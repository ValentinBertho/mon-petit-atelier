package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.ReceptionItemStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "vehicle_reception_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VehicleReceptionItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reception_id", nullable = false)
    private VehicleReception reception;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReceptionItemStatus status;

    @Column(length = 500)
    private String notes;

    @Column(name = "photo_url")
    private String photoUrl;
}
