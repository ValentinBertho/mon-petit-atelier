package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.RepairOrderTemplate;
import com.monpetitatelier.entity.RepairOrderTemplateLine;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.RepairOrderTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RepairOrderTemplateService {

    private final RepairOrderTemplateRepository templateRepository;
    private final GarageRepository garageRepository;

    @Transactional(readOnly = true)
    public List<RepairOrderTemplate> listByGarage(UUID garageId) {
        return templateRepository.findByGarageIdOrderByName(garageId);
    }

    @Transactional(readOnly = true)
    public RepairOrderTemplate getById(UUID id, UUID garageId) {
        return templateRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrderTemplate", "id", id));
    }

    @Transactional
    public RepairOrderTemplate create(UUID garageId, String name, String description,
                                      List<RepairOrderTemplateLine> lines) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        RepairOrderTemplate template = RepairOrderTemplate.builder()
                .garage(garage)
                .name(name)
                .description(description)
                .lines(new ArrayList<>())
                .build();

        if (lines != null) {
            for (RepairOrderTemplateLine line : lines) {
                line.setTemplate(template);
                template.getLines().add(line);
            }
        }

        return templateRepository.save(template);
    }

    @Transactional
    public RepairOrderTemplate update(UUID id, UUID garageId, String name, String description,
                                      List<RepairOrderTemplateLine> lines) {
        RepairOrderTemplate template = getById(id, garageId);
        template.setName(name);
        if (description != null) template.setDescription(description);

        template.getLines().clear();
        if (lines != null) {
            for (RepairOrderTemplateLine line : lines) {
                line.setTemplate(template);
                template.getLines().add(line);
            }
        }

        return templateRepository.save(template);
    }

    @Transactional
    public void delete(UUID id, UUID garageId) {
        RepairOrderTemplate template = getById(id, garageId);
        templateRepository.delete(template);
    }
}
