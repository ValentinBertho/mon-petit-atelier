package com.monpetitatelier.service;

import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AvailabilityRepository;
import com.monpetitatelier.repository.GarageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AvailabilityService {

    private final AvailabilityRepository availabilityRepository;
    private final GarageRepository garageRepository;

    @Transactional
    public Availability createAvailability(UUID garageId, Availability availability) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        availability.setGarage(garage);
        return availabilityRepository.save(availability);
    }

    public List<Availability> getAvailabilities(UUID garageId) {
        return availabilityRepository.findByGarageIdAndActiveTrue(garageId);
    }

    @Transactional
    public Availability updateAvailability(UUID id, UUID garageId, Availability updates) {
        Availability availability = availabilityRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Availability", "id", id));

        if (updates.getDayOfWeek() != null) {
            availability.setDayOfWeek(updates.getDayOfWeek());
        }
        if (updates.getStartTime() != null) {
            availability.setStartTime(updates.getStartTime());
        }
        if (updates.getEndTime() != null) {
            availability.setEndTime(updates.getEndTime());
        }
        if (updates.getSlotDurationMinutes() != null) {
            availability.setSlotDurationMinutes(updates.getSlotDurationMinutes());
        }
        if (updates.getMaxConcurrentAppointments() > 0) {
            availability.setMaxConcurrentAppointments(updates.getMaxConcurrentAppointments());
        }

        return availabilityRepository.save(availability);
    }

    @Transactional
    public void deleteAvailability(UUID id, UUID garageId) {
        Availability availability = availabilityRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Availability", "id", id));
        availabilityRepository.delete(availability);
    }
}
