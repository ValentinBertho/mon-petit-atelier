package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

/** Modèle d'e-mail de l'équipe, envoyé à un atelier depuis sa fiche par la messagerie. */
@Entity
@Table(name = "admin_email_templates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminEmailTemplate extends BaseEntity {

    @Column(name = "template_key", nullable = false, unique = true, length = 40)
    private String templateKey;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "subject", nullable = false, length = 200)
    private String subject;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(name = "position", nullable = false)
    private int position;
}
