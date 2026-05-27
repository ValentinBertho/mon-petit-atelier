package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageModuleEntity;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.exception.ModuleNotEnabledException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageModuleRepository;
import com.monpetitatelier.repository.GarageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GarageModuleService {

    private final GarageModuleRepository garageModuleRepository;
    private final GarageRepository garageRepository;

    @Transactional(readOnly = true)
    public List<GarageModule> getEnabledModules(UUID garageId) {
        return garageModuleRepository.findEnabledModulesByGarageId(garageId);
    }

    @Transactional(readOnly = true)
    public List<GarageModuleEntity> getAllModules(UUID garageId) {
        return garageModuleRepository.findByGarageId(garageId);
    }

    @Transactional(readOnly = true)
    public boolean isModuleEnabled(UUID garageId, GarageModule module) {
        return garageModuleRepository.existsByGarageIdAndModuleAndEnabledTrue(garageId, module);
    }

    public void requireModule(UUID garageId, GarageModule module) {
        if (!isModuleEnabled(garageId, module)) {
            throw new ModuleNotEnabledException(module.name());
        }
    }

    @Transactional
    public void toggleModule(UUID garageId, GarageModule module, boolean enabled) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        GarageModuleEntity entity = garageModuleRepository
                .findByGarageIdAndModule(garageId, module)
                .orElseGet(() -> GarageModuleEntity.builder()
                        .garage(garage)
                        .module(module)
                        .build());

        entity.setEnabled(enabled);
        if (enabled) {
            entity.setEnabledAt(LocalDateTime.now());
        }
        garageModuleRepository.save(entity);
    }

    @Transactional
    public void initializeModulesForGarage(Garage garage) {
        for (GarageModule module : GarageModule.values()) {
            if (garageModuleRepository.findByGarageIdAndModule(garage.getId(), module).isEmpty()) {
                GarageModuleEntity entity = GarageModuleEntity.builder()
                        .garage(garage)
                        .module(module)
                        .enabled(true)
                        .enabledAt(LocalDateTime.now())
                        .build();
                garageModuleRepository.save(entity);
            }
        }
    }
}
