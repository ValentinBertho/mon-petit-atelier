package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminFollowUpSend;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AdminFollowUpSendRepository extends JpaRepository<AdminFollowUpSend, UUID> {
    boolean existsByRuleKeyAndGarageId(String ruleKey, UUID garageId);
    List<AdminFollowUpSend> findTop50ByOrderByCreatedAtDesc();
}
