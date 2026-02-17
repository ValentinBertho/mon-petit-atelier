package com.monpetitatelier.repository;

import com.monpetitatelier.entity.WorkshopCatalogItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkshopCatalogItemRepository extends JpaRepository<WorkshopCatalogItem, UUID> {
    List<WorkshopCatalogItem> findByGarageIdAndActiveTrueOrderByNameAsc(UUID garageId);
    List<WorkshopCatalogItem> findByGarageIdOrderByNameAsc(UUID garageId);
    Optional<WorkshopCatalogItem> findByIdAndGarageId(UUID id, UUID garageId);
}
