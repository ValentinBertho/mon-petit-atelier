package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/** Journal des relances automatiques : une ligne par règle et par atelier, jamais deux. */
@Entity
@Table(name = "admin_follow_up_sends", uniqueConstraints =
        @UniqueConstraint(name = "uq_follow_up_send_rule_garage", columnNames = {"rule_key", "garage_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminFollowUpSend extends BaseEntity {

    @Column(name = "rule_key", nullable = false, length = 40)
    private String ruleKey;

    @Column(name = "garage_id", nullable = false)
    private UUID garageId;

    @Column(name = "conversation_id")
    private UUID conversationId;

    @Column(nullable = false)
    private boolean sent;
}
