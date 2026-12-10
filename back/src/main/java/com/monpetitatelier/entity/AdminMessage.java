package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.AdminMessageDirection;
import com.monpetitatelier.entity.enums.AdminMessageStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "admin_messages", indexes = {
        @Index(name = "idx_admin_messages_conversation", columnList = "conversation_id, created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminMessage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private AdminConversation conversation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AdminMessageDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AdminMessageStatus status;

    @Column(name = "from_email", length = 180)
    private String fromEmail;

    @Column(name = "from_name", length = 200)
    private String fromName;

    @Column(name = "to_email", length = 180)
    private String toEmail;

    @Column(length = 200)
    private String subject;

    /** Texte brut : jamais affiché comme HTML dans l'admin. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    /** Noms des pièces jointes reçues (non conservées), séparés par des virgules. */
    @Column(name = "attachment_names", length = 1000)
    private String attachmentNames;

    /** Identifiant Resend : un e-mail reçu deux fois (webhook rejoué) n'est rangé qu'une fois. */
    @Column(name = "provider_message_id", unique = true, length = 100)
    private String providerMessageId;

    @Column(name = "sent_by_name", length = 200)
    private String sentByName;

    @Column(name = "error_message", length = 500)
    private String errorMessage;
}
