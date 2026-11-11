package com.monpetitatelier.repository;

import com.monpetitatelier.entity.InspectionReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InspectionReportRepository extends JpaRepository<InspectionReport, UUID> {

    Optional<InspectionReport> findByRepairOrderId(UUID repairOrderId);

    List<InspectionReport> findByRepairOrderGarageIdOrderByCreatedAtDesc(UUID garageId);

    List<InspectionReport> findByRepairOrderClientId(UUID clientId);

    /** Inspections d'un véhicule dans un atelier, de la plus ancienne à la plus récente. */
    @Query("""
            SELECT DISTINCT r FROM InspectionReport r
            JOIN FETCH r.repairOrder ro
            LEFT JOIN FETCH r.items
            WHERE ro.vehicle.id = :vehicleId AND ro.garage.id = :garageId
            ORDER BY r.createdAt ASC
            """)
    List<InspectionReport> findForVehicleHealth(@Param("vehicleId") UUID vehicleId, @Param("garageId") UUID garageId);

    @Query("""
            SELECT r FROM InspectionReport r
            JOIN FETCH r.repairOrder ro
            WHERE r.createdAt >= :from AND r.createdAt < :to AND ro.vehicle IS NOT NULL
            """)
    List<InspectionReport> findCreatedBetween(@Param("from") java.time.LocalDateTime from,
                                              @Param("to") java.time.LocalDateTime to);
}
