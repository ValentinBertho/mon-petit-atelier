package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.WorkshopCatalogItemRequest;
import com.monpetitatelier.dto.response.WorkshopCatalogItemResponse;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.service.WorkshopCatalogService;
import jakarta.validation.Valid;
import com.monpetitatelier.security.GarageAccessValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Liste de prix de l'atelier, commune à l'agenda et aux documents : lisible quels que soient les
 * modules actifs, modifiable par le gérant.
 */
@RestController
@RequestMapping("/garages/{garageId}/catalog-items")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class WorkshopCatalogController {

    private final WorkshopCatalogService workshopCatalogService;

    @GetMapping
    public ResponseEntity<List<WorkshopCatalogItemResponse>> list(@PathVariable UUID garageId,
                                                                  @RequestParam(defaultValue = "false") boolean includeInactive) {
        List<WorkshopCatalogItemResponse> responses = workshopCatalogService.list(garageId, includeInactive).stream()
                .map(this::mapToResponse)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @PostMapping
    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    public ResponseEntity<WorkshopCatalogItemResponse> create(@PathVariable UUID garageId,
                                                              @Valid @RequestBody WorkshopCatalogItemRequest request) {
        GarageService created = workshopCatalogService.create(garageId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(created));
    }

    @PutMapping("/{itemId}")
    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    public ResponseEntity<WorkshopCatalogItemResponse> update(@PathVariable UUID garageId,
                                                              @PathVariable UUID itemId,
                                                              @Valid @RequestBody WorkshopCatalogItemRequest request) {
        GarageService updated = workshopCatalogService.update(garageId, itemId, request);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @DeleteMapping("/{itemId}")
    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    public ResponseEntity<Void> delete(@PathVariable UUID garageId,
                                       @PathVariable UUID itemId) {
        workshopCatalogService.delete(garageId, itemId);
        return ResponseEntity.noContent().build();
    }

    private WorkshopCatalogItemResponse mapToResponse(GarageService item) {
        return WorkshopCatalogItemResponse.builder()
                .id(item.getId())
                .name(item.getName())
                .description(item.getDescription())
                .defaultPriceHt(item.getPriceHt())
                .priceTtc(item.getEstimatedPrice())
                .tvaRate(item.getTvaRate())
                .lineType(item.getLineType())
                .active(item.isActive())
                .bookable(item.isBookable())
                .durationMinutes(item.getDurationMinutes())
                .category(item.getCategory())
                .createdAt(item.getCreatedAt())
                .build();
    }
}
