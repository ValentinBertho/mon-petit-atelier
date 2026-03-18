package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.InspectionTemplateRequest;
import com.monpetitatelier.dto.response.InspectionTemplateResponse;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.InspectionTemplate;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InspectionTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InspectionTemplateService {

    private final InspectionTemplateRepository templateRepository;
    private final GarageRepository garageRepository;

    public InspectionTemplateResponse getTemplate(UUID garageId) {
        List<InspectionTemplate> items = templateRepository.findByGarageIdOrderBySortOrder(garageId);
        return toResponse(items);
    }

    @Transactional
    public InspectionTemplateResponse saveTemplate(UUID garageId, InspectionTemplateRequest request) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        templateRepository.deleteByGarageId(garageId);

        List<InspectionTemplate> saved = Collections.emptyList();
        if (request.getItems() != null && !request.getItems().isEmpty()) {
            int idx = 0;
            List<InspectionTemplate> toSave = new java.util.ArrayList<>();
            for (InspectionTemplateRequest.Item item : request.getItems()) {
                toSave.add(InspectionTemplate.builder()
                        .garage(garage)
                        .category(item.getCategory())
                        .label(item.getLabel())
                        .sortOrder(item.getSortOrder() > 0 ? item.getSortOrder() : idx++)
                        .build());
            }
            saved = templateRepository.saveAll(toSave);
        }
        return toResponse(saved);
    }

    private InspectionTemplateResponse toResponse(List<InspectionTemplate> items) {
        List<InspectionTemplateResponse.Item> dto = items.stream()
                .map(t -> InspectionTemplateResponse.Item.builder()
                        .id(t.getId())
                        .category(t.getCategory().name())
                        .label(t.getLabel())
                        .sortOrder(t.getSortOrder())
                        .build())
                .collect(Collectors.toList());
        return InspectionTemplateResponse.builder().items(dto).build();
    }
}
