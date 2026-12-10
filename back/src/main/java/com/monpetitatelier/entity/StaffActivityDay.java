package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

/** Un jour où un membre d'atelier (gérant, mécanicien) a utilisé l'outil. Purgé à 400 jours. */
@Entity
@Table(name = "staff_activity_days", uniqueConstraints =
        @UniqueConstraint(name = "uq_staff_activity_user_day", columnNames = {"user_id", "activity_day"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffActivityDay extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "garage_id", nullable = false)
    private UUID garageId;

    @Column(name = "activity_day", nullable = false)
    private LocalDate activityDay;
}
