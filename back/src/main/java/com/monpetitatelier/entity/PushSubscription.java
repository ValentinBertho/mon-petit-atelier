package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "push_subscriptions")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PushSubscription extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 512)
    private String endpoint;

    @Column(name = "p256dh", length = 256)
    private String p256dh;

    @Column(name = "auth_key", length = 64)
    private String authKey;
}
