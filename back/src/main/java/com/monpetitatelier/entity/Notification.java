package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.NotificationType;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000, nullable = false)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(name = "sent_by_email")
    private boolean sentByEmail = false;

    @Column(name = "sent_by_sms")
    private boolean sentBySms = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id")
    private Garage garage;

    /** Fiche ouverte au clic : APPOINTMENT, QUOTE, INVOICE, REPAIR_ORDER ou CLIENT. */
    @Column(name = "link_type", length = 30)
    private String linkType;

    @Column(name = "link_id")
    private java.util.UUID linkId;
}
