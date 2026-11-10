package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.dto.request.AvailabilityRequest;
import com.monpetitatelier.dto.response.AvailabilityResponse;
import com.monpetitatelier.entity.Availability;
import com.monpetitatelier.service.AvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/availabilities")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    @GetMapping
    public ResponseEntity<List<AvailabilityResponse>> listAvailabilities(@PathVariable UUID garageId) {
        List<Availability> availabilities = availabilityService.getAvailabilities(garageId);
        List<AvailabilityResponse> responses = availabilities.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PostMapping
    public ResponseEntity<AvailabilityResponse> createAvailability(@PathVariable UUID garageId,
                                                                   @Valid @RequestBody AvailabilityRequest request) {
        Availability availability = Availability.builder()
                .dayOfWeek(request.getDayOfWeek())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .slotDurationMinutes(request.getSlotDurationMinutes())
                .maxConcurrentAppointments(Math.max(1, request.getMaxConcurrentAppointments()))
                .active(true)
                .build();

        Availability saved = availabilityService.createAvailability(garageId, availability);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PutMapping("/{id}")
    public ResponseEntity<AvailabilityResponse> updateAvailability(@PathVariable UUID garageId,
                                                                   @PathVariable UUID id,
                                                                   @Valid @RequestBody AvailabilityRequest request) {
        Availability availability = Availability.builder()
                .dayOfWeek(request.getDayOfWeek())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .slotDurationMinutes(request.getSlotDurationMinutes())
                .maxConcurrentAppointments(Math.max(1, request.getMaxConcurrentAppointments()))
                .build();

        Availability updated = availabilityService.updateAvailability(id, garageId, availability);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAvailability(@PathVariable UUID garageId,
                                                   @PathVariable UUID id) {
        availabilityService.deleteAvailability(id, garageId);
        return ResponseEntity.noContent().build();
    }

    private AvailabilityResponse mapToResponse(Availability availability) {
        return AvailabilityResponse.builder()
                .id(availability.getId())
                .dayOfWeek(availability.getDayOfWeek().name())
                .startTime(availability.getStartTime())
                .endTime(availability.getEndTime())
                .slotDurationMinutes(availability.getSlotDurationMinutes())
                .maxConcurrentAppointments(availability.getMaxConcurrentAppointments())
                .active(availability.isActive())
                .build();
    }
}
