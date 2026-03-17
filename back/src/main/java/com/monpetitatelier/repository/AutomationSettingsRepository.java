package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AutomationSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AutomationSettingsRepository extends JpaRepository<AutomationSettings, UUID> {
    Optional<AutomationSettings> findByGarageId(UUID garageId);
}
