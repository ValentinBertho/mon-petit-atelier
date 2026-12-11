package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Étiquette de suivi (« pilote », « vélo », « à risque »…) posée par l'équipe sur des ateliers. */
@Entity
@Table(name = "admin_tags")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminTag extends BaseEntity {

    @Column(name = "name", nullable = false, unique = true, length = 40)
    private String name;

    @Column(name = "color", nullable = false, length = 20)
    @Builder.Default
    private String color = "grey";

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "admin_garage_tags", joinColumns = @JoinColumn(name = "tag_id"))
    @Column(name = "garage_id")
    @Builder.Default
    private Set<UUID> garageIds = new HashSet<>();
}
