package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.WorkshopCatalogItemRequest;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Liste de prix de l'atelier : prestations réservables, pièces et main d'œuvre, un prix par ligne. */
@Service
@RequiredArgsConstructor
public class WorkshopCatalogService {

    private final GarageServiceRepository garageServiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final GarageManagementService garageManagementService;

    @Transactional(readOnly = true)
    public List<GarageService> list(UUID garageId, boolean includeInactive) {
        return includeInactive
                ? garageServiceRepository.findByGarageIdOrderByNameAsc(garageId)
                : garageServiceRepository.findByGarageIdAndActiveTrueOrderByNameAsc(garageId);
    }

    @Transactional
    public GarageService create(UUID garageId, WorkshopCatalogItemRequest request) {
        GarageService item = GarageService.builder()
                .garage(garageManagementService.getGarageById(garageId))
                .bookable(false)
                .build();
        return garageServiceRepository.save(apply(item, request));
    }

    @Transactional
    public GarageService update(UUID garageId, UUID itemId, WorkshopCatalogItemRequest request) {
        return garageServiceRepository.save(apply(getById(garageId, itemId), request));
    }

    @Transactional
    public void delete(UUID garageId, UUID itemId) {
        GarageService item = getById(garageId, itemId);
        if (appointmentRepository.existsByServiceId(itemId)) {
            throw new ConflictException("« " + item.getName() + " » figure dans des rendez-vous. "
                    + "Désactivez cette ligne : elle ne sera plus proposée et vos rendez-vous la gardent.");
        }
        garageServiceRepository.delete(item);
    }

    public GarageService getById(UUID garageId, UUID itemId) {
        return garageServiceRepository.findByIdAndGarageId(itemId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkshopCatalogItem", "id", itemId));
    }

    private static GarageService apply(GarageService item, WorkshopCatalogItemRequest request) {
        item.setName(request.getName().strip());
        item.setDescription(request.getDescription());
        item.setLineType(request.getLineType());
        item.setActive(request.getActive() == null || request.getActive());
        if (request.getDurationMinutes() != null) {
            item.setDurationMinutes(request.getDurationMinutes());
        }
        if (request.getBookable() != null) {
            item.setBookable(request.getBookable());
            item.setCategory(request.getCategory());
        }
        if (item.isBookable() && item.getDurationMinutes() == null) {
            throw new BadRequestException("Indiquez la durée du rendez-vous.");
        }
        if (request.getPriceTtc() != null) {
            item.priceFromTtc(request.getPriceTtc(), request.getTvaRate());
        } else if (request.getDefaultPriceHt() != null || item.isBookable()) {
            // Une prestation réservable peut rester sans prix : « sur devis ».
            item.priceFromHt(request.getDefaultPriceHt(), request.getTvaRate());
        } else {
            throw new BadRequestException("Indiquez le prix.");
        }
        return item;
    }
}
