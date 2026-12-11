package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Un essai sans inscription, sans rien qui désigne le visiteur : type d'atelier, date, et s'il a
 * créé au moins un document. Survit à l'effacement de l'atelier d'essai. Purgé à 2 ans.
 */
@Entity
@Table(name = "demo_trials")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemoTrial extends BaseEntity {

    @Column(name = "trial_token", nullable = false, length = 64, unique = true)
    private String trialToken;

    @Column(name = "garage_type", nullable = false, length = 20)
    private String garageType;

    /** Atelier d'essai, vidé quand il est effacé. */
    @Column(name = "garage_id")
    private UUID garageId;

    @Column(nullable = false)
    private boolean used;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;
}
