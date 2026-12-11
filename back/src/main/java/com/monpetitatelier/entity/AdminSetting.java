package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;

/** Réglage de l'espace admin (clé, valeur). */
@Entity
@Table(name = "admin_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminSetting extends BaseEntity {

    @Column(name = "setting_key", nullable = false, length = 60, unique = true)
    private String settingKey;

    @Column(name = "setting_value")
    private String settingValue;
}
