package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminKpiTarget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AdminKpiTargetRepository extends JpaRepository<AdminKpiTarget, UUID> {

    Optional<AdminKpiTarget> findByKpiKey(String kpiKey);
}
