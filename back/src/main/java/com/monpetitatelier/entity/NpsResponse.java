package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Avis d'un gérant (0 à 10, commentaire facultatif). Sans note : la question a été fermée. Purgé à 2 ans. */
@Entity
@Table(name = "nps_responses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NpsResponse extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "garage_id", nullable = false)
    private UUID garageId;

    private Integer score;

    @Column(length = 1000)
    private String comment;
}
