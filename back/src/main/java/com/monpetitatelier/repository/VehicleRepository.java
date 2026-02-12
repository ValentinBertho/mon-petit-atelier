package com.monpetitatelier.repository;

import com.monpetitatelier.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    List<Vehicle> findByClientId(UUID clientId);

    List<Vehicle> findByGarageId(UUID garageId);

    Optional<Vehicle> findByIdAndGarageId(UUID id, UUID garageId);

    Optional<Vehicle> findByRegistrationNumberAndGarageId(String registrationNumber, UUID garageId);

    long countByGarageId(UUID garageId);
}
