package com.monpetitatelier.repository;

import com.monpetitatelier.entity.InspectionTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface InspectionTemplateRepository extends JpaRepository<InspectionTemplate, UUID> {

    List<InspectionTemplate> findByGarageIdOrderBySortOrder(UUID garageId);

    void deleteByGarageId(UUID garageId);
}
