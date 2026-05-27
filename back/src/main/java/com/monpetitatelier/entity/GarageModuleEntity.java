package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.GarageModule;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "garage_modules", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"garage_id", "module"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GarageModuleEntity extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private GarageModule module;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = true;

    @Column(name = "enabled_at")
    private LocalDateTime enabledAt;
}
