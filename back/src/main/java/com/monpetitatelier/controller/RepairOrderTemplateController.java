package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.security.RequiresModule;
import com.monpetitatelier.dto.request.RepairOrderTemplateRequest;
import com.monpetitatelier.dto.response.RepairOrderTemplateLineResponse;
import com.monpetitatelier.dto.response.RepairOrderTemplateResponse;
import com.monpetitatelier.entity.RepairOrderTemplate;
import com.monpetitatelier.entity.RepairOrderTemplateLine;
import com.monpetitatelier.service.RepairOrderTemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/repair-order-templates")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
@RequiresModule(GarageModule.COMMERCIAL)
public class RepairOrderTemplateController {

    private final RepairOrderTemplateService templateService;

    @GetMapping
    public ResponseEntity<List<RepairOrderTemplateResponse>> list(@PathVariable UUID garageId) {
        List<RepairOrderTemplate> templates = templateService.listByGarage(garageId);
        return ResponseEntity.ok(templates.stream().map(this::toResponse).collect(Collectors.toList()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RepairOrderTemplateResponse> get(@PathVariable UUID garageId, @PathVariable UUID id) {
        return ResponseEntity.ok(toResponse(templateService.getById(id, garageId)));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PostMapping
    public ResponseEntity<RepairOrderTemplateResponse> create(@PathVariable UUID garageId,
                                                               @Valid @RequestBody RepairOrderTemplateRequest request) {
        List<RepairOrderTemplateLine> lines = buildLines(request);
        RepairOrderTemplate created = templateService.create(garageId, request.getName(), request.getDescription(), lines);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PutMapping("/{id}")
    public ResponseEntity<RepairOrderTemplateResponse> update(@PathVariable UUID garageId,
                                                               @PathVariable UUID id,
                                                               @Valid @RequestBody RepairOrderTemplateRequest request) {
        List<RepairOrderTemplateLine> lines = buildLines(request);
        RepairOrderTemplate updated = templateService.update(id, garageId, request.getName(), request.getDescription(), lines);
        return ResponseEntity.ok(toResponse(updated));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID garageId, @PathVariable UUID id) {
        templateService.delete(id, garageId);
        return ResponseEntity.noContent().build();
    }

    private List<RepairOrderTemplateLine> buildLines(RepairOrderTemplateRequest request) {
        if (request.getLines() == null) return Collections.emptyList();
        return request.getLines().stream().map(lr -> RepairOrderTemplateLine.builder()
                .description(lr.getDescription())
                .quantity(lr.getQuantity())
                .unitPrice(lr.getUnitPrice())
                .tvaRate(lr.getTvaRate())
                .lineType(lr.getLineType() != null ? lr.getLineType() : "PART")
                .build()
        ).collect(Collectors.toList());
    }

    private RepairOrderTemplateResponse toResponse(RepairOrderTemplate t) {
        List<RepairOrderTemplateLineResponse> lineResponses = t.getLines() != null
                ? t.getLines().stream().map(l -> RepairOrderTemplateLineResponse.builder()
                        .id(l.getId())
                        .description(l.getDescription())
                        .quantity(l.getQuantity())
                        .unitPrice(l.getUnitPrice())
                        .tvaRate(l.getTvaRate())
                        .lineType(l.getLineType())
                        .build()).collect(Collectors.toList())
                : Collections.emptyList();

        return RepairOrderTemplateResponse.builder()
                .id(t.getId())
                .name(t.getName())
                .description(t.getDescription())
                .lines(lineResponses)
                .build();
    }
}
