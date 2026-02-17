package com.monpetitatelier.repository;

import com.monpetitatelier.entity.WorkshopCreationRequest;
import com.monpetitatelier.entity.enums.WorkshopRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface WorkshopCreationRequestRepository extends JpaRepository<WorkshopCreationRequest, UUID> {
    List<WorkshopCreationRequest> findByStatusOrderByCreatedAtDesc(WorkshopRequestStatus status);
    long countByStatus(WorkshopRequestStatus status);
}
