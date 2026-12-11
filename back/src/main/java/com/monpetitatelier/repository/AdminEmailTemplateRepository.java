package com.monpetitatelier.repository;

import com.monpetitatelier.entity.AdminEmailTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AdminEmailTemplateRepository extends JpaRepository<AdminEmailTemplate, UUID> {
    List<AdminEmailTemplate> findAllByOrderByPositionAscNameAsc();
    Optional<AdminEmailTemplate> findByTemplateKey(String templateKey);
}
