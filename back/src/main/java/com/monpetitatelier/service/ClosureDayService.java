package com.monpetitatelier.service;

import com.monpetitatelier.entity.ClosureDay;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.ClosureDayRepository;
import com.monpetitatelier.repository.GarageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClosureDayService {

    private final ClosureDayRepository closureDayRepository;
    private final GarageRepository garageRepository;

    @Transactional
    public ClosureDay createClosureDay(UUID garageId, ClosureDay closureDay) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        closureDay.setGarage(garage);
        return closureDayRepository.save(closureDay);
    }

    public ClosureDay getClosureDayById(UUID id, UUID garageId) {
        return closureDayRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("ClosureDay", "id", id));
    }

    public List<ClosureDay> getClosureDaysByGarage(UUID garageId) {
        return closureDayRepository.findByGarageId(garageId);
    }

    public List<ClosureDay> getClosureDays(UUID garageId, LocalDate startDate, LocalDate endDate) {
        return closureDayRepository.findByGarageIdAndClosureDateBetween(garageId, startDate, endDate);
    }

    @Transactional
    public ClosureDay updateClosureDay(UUID id, UUID garageId, ClosureDay updates) {
        ClosureDay closureDay = closureDayRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("ClosureDay", "id", id));

        if (updates.getClosureDate() != null) {
            closureDay.setClosureDate(updates.getClosureDate());
        }
        if (updates.getReason() != null) {
            closureDay.setReason(updates.getReason());
        }

        return closureDayRepository.save(closureDay);
    }

    @Transactional
    public void deleteClosureDay(UUID id, UUID garageId) {
        ClosureDay closureDay = closureDayRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("ClosureDay", "id", id));
        closureDayRepository.delete(closureDay);
    }
}
