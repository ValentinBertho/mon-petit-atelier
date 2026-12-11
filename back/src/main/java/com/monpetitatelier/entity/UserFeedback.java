package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Retour envoyé depuis l'application (bug, question, suggestion). La page d'origine est gardée
 * sous forme de modèle de route, jamais l'adresse réelle. Purgé 2 ans après son traitement.
 */
@Entity
@Table(name = "user_feedback")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserFeedback extends BaseEntity {

    public static final String NEW = "NEW";
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String DONE = "DONE";

    @Column(name = "type", nullable = false, length = 20)
    private String type;

    @Column(name = "subject", nullable = false, length = 200)
    private String subject;

    @Column(name = "message", nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column(name = "route", length = 200)
    private String route;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "garage_id")
    private UUID garageId;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = NEW;

    @Column(name = "conversation_id")
    private UUID conversationId;

    @Column(name = "handled_at")
    private LocalDateTime handledAt;
}
