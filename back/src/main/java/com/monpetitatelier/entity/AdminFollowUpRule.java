package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

/** Relance automatique d'un atelier (coupée par défaut), avec l'e-mail type qu'elle envoie. */
@Entity
@Table(name = "admin_follow_up_rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminFollowUpRule extends BaseEntity {

    public static final String NEVER_CONNECTED = "never_connected";
    public static final String ONBOARDING_PENDING = "onboarding_pending";
    public static final String INACTIVE = "inactive";

    @Column(name = "rule_key", nullable = false, length = 40, unique = true)
    private String ruleKey;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "template_key", nullable = false, length = 40)
    private String templateKey;

    @Column(name = "updated_by", length = 180)
    private String updatedBy;
}
