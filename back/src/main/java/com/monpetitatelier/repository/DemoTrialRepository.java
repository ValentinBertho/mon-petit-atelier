package com.monpetitatelier.repository;

import com.monpetitatelier.entity.DemoTrial;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface DemoTrialRepository extends JpaRepository<DemoTrial, UUID> {
    Optional<DemoTrial> findByTrialToken(String trialToken);
    Optional<DemoTrial> findByGarageId(UUID garageId);
    boolean existsByTrialToken(String trialToken);

    @Modifying
    @Query("DELETE FROM DemoTrial t WHERE t.createdAt < :before")
    int deleteByCreatedAtBefore(@Param("before") LocalDateTime before);
}
