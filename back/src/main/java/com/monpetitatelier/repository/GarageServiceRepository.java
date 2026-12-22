package com.monpetitatelier.repository;

import com.monpetitatelier.entity.GarageService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GarageServiceRepository extends JpaRepository<GarageService, UUID> {

    List<GarageService> findByGarageIdAndActiveTrueAndBookableTrueOrderByNameAsc(UUID garageId);

    List<GarageService> findByGarageIdAndActiveTrueOrderByNameAsc(UUID garageId);

    List<GarageService> findByGarageIdOrderByNameAsc(UUID garageId);

    List<GarageService> findByGarageId(UUID garageId);

    Optional<GarageService> findByIdAndGarageId(UUID id, UUID garageId);
}
