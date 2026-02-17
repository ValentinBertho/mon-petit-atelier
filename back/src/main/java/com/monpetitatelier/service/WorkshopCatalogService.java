package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.WorkshopCatalogItem;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.WorkshopCatalogItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WorkshopCatalogService {

    private final WorkshopCatalogItemRepository workshopCatalogItemRepository;
    private final GarageManagementService garageManagementService;

    public List<WorkshopCatalogItem> list(UUID garageId, boolean includeInactive) {
        if (includeInactive) {
            return workshopCatalogItemRepository.findByGarageIdOrderByNameAsc(garageId);
        }
        return workshopCatalogItemRepository.findByGarageIdAndActiveTrueOrderByNameAsc(garageId);
    }

    @Transactional
    public WorkshopCatalogItem create(UUID garageId, WorkshopCatalogItem item) {
        Garage garage = garageManagementService.getGarageById(garageId);
        item.setGarage(garage);
        return workshopCatalogItemRepository.save(item);
    }

    @Transactional
    public WorkshopCatalogItem update(UUID garageId, UUID itemId, WorkshopCatalogItem updates) {
        WorkshopCatalogItem item = getById(garageId, itemId);
        item.setName(updates.getName());
        item.setDescription(updates.getDescription());
        item.setDefaultPriceHt(updates.getDefaultPriceHt());
        item.setTvaRate(updates.getTvaRate());
        item.setLineType(updates.getLineType());
        item.setActive(updates.isActive());
        return workshopCatalogItemRepository.save(item);
    }

    @Transactional
    public void delete(UUID garageId, UUID itemId) {
        WorkshopCatalogItem item = getById(garageId, itemId);
        workshopCatalogItemRepository.delete(item);
    }

    public WorkshopCatalogItem getById(UUID garageId, UUID itemId) {
        return workshopCatalogItemRepository.findByIdAndGarageId(itemId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkshopCatalogItem", "id", itemId));
    }
}
