package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminFollowUpRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AdminFollowUpRuleRepository extends JpaRepository<AdminFollowUpRule, UUID> {
    Optional<AdminFollowUpRule> findByRuleKey(String ruleKey);
}
