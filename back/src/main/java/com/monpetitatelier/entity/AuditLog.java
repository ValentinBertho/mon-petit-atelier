package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Immutable audit trail entry.
 * Used to track sensitive operations for security auditing and GDPR accountability.
 */
@Entity
@Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_user_id",    columnList = "user_id"),
        @Index(name = "idx_audit_action",     columnList = "action"),
        @Index(name = "idx_audit_created_at", columnList = "created_at"),
        @Index(name = "idx_audit_entity",     columnList = "entity_type, entity_id"),
        @Index(name = "idx_audit_garage_created", columnList = "garage_id, created_at")
})
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** UUID of the authenticated user (null for anonymous actions). */
    @Column(name = "user_id")
    private UUID userId;

    /**
     * Atelier concerné par l'action, pour que son gérant puisse la retrouver.
     * {@code null} pour les actions de plateforme (connexion, admin, RAZ).
     */
    @Column(name = "garage_id")
    private UUID garageId;

    @Column(name = "user_email", length = 255)
    private String userEmail;

    /**
     * Action category, e.g.
     * AUTH:LOGIN_SUCCESS, AUTH:LOGIN_FAILED,
     * APPOINTMENT:CANCELLED, CLIENT:DELETED, etc.
     */
    @Column(nullable = false, length = 80)
    private String action;

    @Column(name = "entity_type", length = 60)
    private String entityType;

    @Column(name = "entity_id", length = 36)
    private String entityId;

    /** Human-readable description or JSON diff. */
    @Column(length = 2000)
    private String detail;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
