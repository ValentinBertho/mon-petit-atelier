package com.monpetitatelier.repository;

import com.monpetitatelier.entity.InspectionReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InspectionReportRepository extends JpaRepository<InspectionReport, UUID> {

    Optional<InspectionReport> findByRepairOrderId(UUID repairOrderId);

    List<InspectionReport> findByRepairOrderGarageIdOrderByCreatedAtDesc(UUID garageId);

    List<InspectionReport> findByRepairOrderClientId(UUID clientId);
}
