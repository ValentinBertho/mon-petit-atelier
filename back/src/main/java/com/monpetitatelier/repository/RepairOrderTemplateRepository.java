package com.monpetitatelier.repository;

import com.monpetitatelier.entity.RepairOrderTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RepairOrderTemplateRepository extends JpaRepository<RepairOrderTemplate, UUID> {

    @Query("SELECT DISTINCT t FROM RepairOrderTemplate t LEFT JOIN FETCH t.lines WHERE t.garage.id = :garageId ORDER BY t.name")
    List<RepairOrderTemplate> findByGarageIdOrderByName(@Param("garageId") UUID garageId);

    @Query("SELECT t FROM RepairOrderTemplate t LEFT JOIN FETCH t.lines WHERE t.id = :id AND t.garage.id = :garageId")
    Optional<RepairOrderTemplate> findByIdAndGarageId(@Param("id") UUID id, @Param("garageId") UUID garageId);
}
