package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminKpiWeekly;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AdminKpiWeeklyRepository extends JpaRepository<AdminKpiWeekly, UUID> {
    boolean existsByWeekStartAndKpiKey(LocalDate weekStart, String kpiKey);
    List<AdminKpiWeekly> findAllByOrderByWeekStartAsc();
}
