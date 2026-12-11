package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AdminSettingRepository extends JpaRepository<AdminSetting, UUID> {
    Optional<AdminSetting> findBySettingKey(String settingKey);
}
