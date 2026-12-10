package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.AdminContactType;
import com.monpetitatelier.entity.enums.AdminMessageDirection;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Fil d'échanges par e-mail entre l'équipe Mon Petit Atelier et un contact (demande d'atelier,
 * atelier inscrit, client). Les identifiants de la demande, de l'atelier ou du compte sont de
 * simples liens : la base les passe à NULL si la fiche est supprimée, l'historique reste.
 */
@Entity
@Table(name = "admin_conversations", indexes = {
        @Index(name = "idx_admin_conv_last_message", columnList = "last_message_at"),
        @Index(name = "idx_admin_conv_contact_email", columnList = "contact_email")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminConversation extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(name = "contact_email", nullable = false, length = 180)
    private String contactEmail;

    @Column(name = "contact_name", length = 200)
    private String contactName;

    @Enumerated(EnumType.STRING)
    @Column(name = "contact_type", nullable = false, length = 30)
    private AdminContactType contactType;

    @Column(name = "workshop_request_id")
    private UUID workshopRequestId;

    @Column(name = "garage_id")
    private UUID garageId;

    @Column(name = "user_id")
    private UUID userId;

    /** Partie locale de l'adresse de réponse : range la réponse dans cette conversation. */
    @Column(name = "reply_token", nullable = false, unique = true, length = 40)
    private String replyToken;

    @Builder.Default
    @Column(nullable = false)
    private boolean archived = false;

    @Builder.Default
    @Column(name = "unread_count", nullable = false)
    private int unreadCount = 0;

    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    @Column(name = "last_message_preview", length = 200)
    private String lastMessagePreview;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_message_direction", length = 10)
    private AdminMessageDirection lastMessageDirection;
}
