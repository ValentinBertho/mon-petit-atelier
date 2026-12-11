package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Note de l'équipe sur un atelier (suivi interne, jamais visible de l'atelier). */
@Entity
@Table(name = "admin_garage_notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminGarageNote extends BaseEntity {

    @Column(name = "garage_id", nullable = false)
    private UUID garageId;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "author_name", length = 120)
    private String authorName;
}
