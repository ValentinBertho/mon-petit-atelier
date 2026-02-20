package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    List<Vehicle> findByClientId(UUID clientId);

    List<Vehicle> findByGarageId(UUID garageId);

    Optional<Vehicle> findByIdAndGarageId(UUID id, UUID garageId);

    Optional<Vehicle> findByRegistrationNumber(String registrationNumber);

    @Query("SELECT v FROM Vehicle v WHERE " +
            "REPLACE(REPLACE(v.registrationNumber, '-', ''), '.', '') = :cleanedNumber")
    Optional<Vehicle> findByCleanedRegistrationNumber(@Param("cleanedNumber") String cleanedNumber);

    @Query("SELECT v FROM Vehicle v WHERE v.garage.id = :garageId AND " +
            "UPPER(REPLACE(REPLACE(REPLACE(v.registrationNumber, '-', ''), '.', ''), ' ', '')) = :cleanedNumber")
    Optional<Vehicle> findByGarageIdAndCleanedRegistrationNumber(@Param("garageId") UUID garageId,
                                                                  @Param("cleanedNumber") String cleanedNumber);

    long countByGarageId(UUID garageId);
}
