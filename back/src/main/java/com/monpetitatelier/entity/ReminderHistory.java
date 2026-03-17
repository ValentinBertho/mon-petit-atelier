package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Tracks sent reminders to avoid sending the same reminder twice.
 */
@Entity
@Table(name = "reminder_history", indexes = {
        @Index(name = "idx_reminder_history_lookup", columnList = "reminder_type, entity_type, entity_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReminderHistory extends BaseEntity {

    @Column(name = "reminder_type", nullable = false, length = 50)
    private String reminderType;

    @Column(name = "entity_type", nullable = false, length = 30)
    private String entityType;

    @Column(name = "entity_id", nullable = false)
    private UUID entityId;

    @Column(name = "sent_at", nullable = false)
    @Builder.Default
    private LocalDateTime sentAt = LocalDateTime.now();
}
