package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    @Query("SELECT v FROM Vehicle v WHERE v.client.id = :clientId AND v.archived = false")
    List<Vehicle> findByClientId(@Param("clientId") UUID clientId);

    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false")
    List<Vehicle> findByGarageId(@Param("garageId") UUID garageId);

    Optional<Vehicle> findByIdAndGarageId(UUID id, UUID garageId);

    Optional<Vehicle> findByRegistrationNumber(String registrationNumber);

    @Query("SELECT v FROM Vehicle v WHERE " +
            "REPLACE(REPLACE(v.registrationNumber, '-', ''), '.', '') = :cleanedNumber")
    Optional<Vehicle> findByCleanedRegistrationNumber(@Param("cleanedNumber") String cleanedNumber);

    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND " +
            "UPPER(REPLACE(REPLACE(REPLACE(v.registrationNumber, '-', ''), '.', ''), ' ', '')) = :cleanedNumber AND v.archived = false")
    Optional<Vehicle> findByGarageIdAndCleanedRegistrationNumber(@Param("garageId") UUID garageId,
                                                                  @Param("cleanedNumber") String cleanedNumber);

    @Query("SELECT COUNT(v) FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false")
    long countByGarageId(@Param("garageId") UUID garageId);

    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = true ORDER BY v.archivedAt DESC")
    List<Vehicle> findArchivedByGarageId(@Param("garageId") UUID garageId);

    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false AND " +
           "REPLACE(REPLACE(UPPER(v.registrationNumber), '-', ''), ' ', '') LIKE " +
           "CONCAT('%', REPLACE(REPLACE(UPPER(:plate), '-', ''), ' ', ''), '%')")
    List<Vehicle> findByGarageIdAndPlateContaining(@Param("garageId") UUID garageId, @Param("plate") String plate);

    /** Vehicles with MOT date exactly on the target date (for CT reminder). */
    @Query("SELECT v FROM Vehicle v WHERE v.archived = false AND v.nextMotDate = :targetDate AND v.client IS NOT NULL")
    List<Vehicle> findByNextMotDate(@Param("targetDate") LocalDate targetDate);

    /** Vehicles with next service date exactly on the target date (for maintenance reminder). */
    @Query("SELECT v FROM Vehicle v WHERE v.archived = false AND v.nextServiceDate = :targetDate AND v.client IS NOT NULL")
    List<Vehicle> findByNextServiceDate(@Param("targetDate") LocalDate targetDate);

    /** Count vehicles for a garage with CT due within the next [from, to] range. */
    @Query("SELECT COUNT(v) FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false AND v.nextMotDate BETWEEN :from AND :to")
    long countByGarageIdAndNextMotDateBetween(@Param("garageId") UUID garageId,
                                              @Param("from") LocalDate from,
                                              @Param("to") LocalDate to);

    /** Count active vehicles for a garage that have had no repair order since cutoffDate. */
    @Query("SELECT COUNT(v) FROM Vehicle v WHERE v.garage.id = :garageId AND v.archived = false " +
           "AND NOT EXISTS (SELECT r FROM RepairOrder r WHERE r.vehicle.id = v.id AND r.createdAt >= :cutoff)")
    long countVehiclesWithoutRecentVisit(@Param("garageId") UUID garageId,
                                         @Param("cutoff") java.time.LocalDateTime cutoff);
}
