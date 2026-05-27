package com.monpetitatelier.controller;

import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.security.RequiresModule;
import com.monpetitatelier.dto.request.WorkshopCatalogItemRequest;
import com.monpetitatelier.dto.response.WorkshopCatalogItemResponse;
import com.monpetitatelier.entity.WorkshopCatalogItem;
import com.monpetitatelier.service.WorkshopCatalogService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/catalog-items")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
@RequiresModule(GarageModule.COMMERCIAL)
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
    public ResponseEntity<WorkshopCatalogItemResponse> create(@PathVariable UUID garageId,
                                                              @Valid @RequestBody WorkshopCatalogItemRequest request) {
        WorkshopCatalogItem created = workshopCatalogService.create(garageId, mapToEntity(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(created));
    }

    @PutMapping("/{itemId}")
    public ResponseEntity<WorkshopCatalogItemResponse> update(@PathVariable UUID garageId,
                                                              @PathVariable UUID itemId,
                                                              @Valid @RequestBody WorkshopCatalogItemRequest request) {
        WorkshopCatalogItem updated = workshopCatalogService.update(garageId, itemId, mapToEntity(request));
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @DeleteMapping("/{itemId}")
    public ResponseEntity<Void> delete(@PathVariable UUID garageId,
                                       @PathVariable UUID itemId) {
        workshopCatalogService.delete(garageId, itemId);
        return ResponseEntity.noContent().build();
    }

    private WorkshopCatalogItem mapToEntity(WorkshopCatalogItemRequest request) {
        return WorkshopCatalogItem.builder()
                .name(request.getName())
                .description(request.getDescription())
                .defaultPriceHt(request.getDefaultPriceHt())
                .tvaRate(request.getTvaRate())
                .lineType(request.getLineType())
                .active(request.getActive() == null || request.getActive())
                .build();
    }

    private WorkshopCatalogItemResponse mapToResponse(WorkshopCatalogItem item) {
        return WorkshopCatalogItemResponse.builder()
                .id(item.getId())
                .name(item.getName())
                .description(item.getDescription())
                .defaultPriceHt(item.getDefaultPriceHt())
                .tvaRate(item.getTvaRate())
                .lineType(item.getLineType())
                .active(item.isActive())
                .createdAt(item.getCreatedAt())
                .build();
    }
}
