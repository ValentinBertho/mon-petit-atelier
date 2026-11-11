package com.monpetitatelier.repository;

import com.monpetitatelier.entity.InspectionReportItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InspectionReportItemRepository extends JpaRepository<InspectionReportItem, UUID> {

    /** Point d'inspection d'un véhicule de cet atelier, introuvable depuis un autre atelier. */
    @Query("""
            SELECT i FROM InspectionReportItem i
            WHERE i.id = :itemId
              AND i.report.repairOrder.garage.id = :garageId
              AND i.report.repairOrder.vehicle.id = :vehicleId
            """)
    Optional<InspectionReportItem> findForVehicle(@Param("itemId") UUID itemId,
                                                  @Param("garageId") UUID garageId,
                                                  @Param("vehicleId") UUID vehicleId);
}
