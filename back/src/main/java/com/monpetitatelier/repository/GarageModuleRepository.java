package com.monpetitatelier.repository;

import com.monpetitatelier.entity.GarageModuleEntity;
import com.monpetitatelier.entity.enums.GarageModule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GarageModuleRepository extends JpaRepository<GarageModuleEntity, UUID> {

    List<GarageModuleEntity> findByGarageId(UUID garageId);

    Optional<GarageModuleEntity> findByGarageIdAndModule(UUID garageId, GarageModule module);

    @Query("SELECT gm.module FROM GarageModuleEntity gm WHERE gm.garage.id = :garageId AND gm.enabled = true")
    List<GarageModule> findEnabledModulesByGarageId(UUID garageId);

    boolean existsByGarageIdAndModuleAndEnabledTrue(UUID garageId, GarageModule module);
}
