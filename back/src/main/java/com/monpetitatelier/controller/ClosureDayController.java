package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.dto.request.ClosureDayRequest;
import com.monpetitatelier.dto.response.ClosureDayResponse;
import com.monpetitatelier.dto.response.HolidayResponse;
import com.monpetitatelier.entity.ClosureDay;
import com.monpetitatelier.service.ClosureDayService;
import com.monpetitatelier.util.PublicHoliday;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/closure-days")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class ClosureDayController {

    private final ClosureDayService closureDayService;

    @GetMapping
    public ResponseEntity<List<ClosureDayResponse>> listClosureDays(@PathVariable UUID garageId) {
        List<ClosureDay> closureDays = closureDayService.getClosureDaysByGarage(garageId);
        List<ClosureDayResponse> responses = closureDays.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PostMapping
    @Transactional
    public ResponseEntity<ClosureDayResponse> createClosureDay(@PathVariable UUID garageId,
                                                                @Valid @RequestBody ClosureDayRequest request) {
        ClosureDay closureDay = ClosureDay.builder()
                .closureDate(request.getClosureDate())
                .reason(request.getReason())
                .build();

        ClosureDay saved = closureDayService.createClosureDay(garageId, closureDay);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteClosureDay(@PathVariable UUID garageId,
                                                  @PathVariable UUID id) {
        closureDayService.deleteClosureDay(id, garageId);
        return ResponseEntity.noContent().build();
    }

    /** Jours fériés : l'atelier est fermé, sauf ceux où le gérant a choisi d'ouvrir. */
    @GetMapping("/holidays")
    public ResponseEntity<List<HolidayResponse>> listHolidays(@PathVariable UUID garageId) {
        return ResponseEntity.ok(closureDayService.getHolidays(garageId).stream().map(HolidayResponse::of).toList());
    }

    @PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
    @PutMapping("/holidays/{holiday}")
    @Transactional
    public ResponseEntity<List<HolidayResponse>> setHolidayOpen(@PathVariable UUID garageId,
                                                                 @PathVariable PublicHoliday holiday,
                                                                 @RequestParam boolean open) {
        return ResponseEntity.ok(closureDayService.setHolidayOpen(garageId, holiday, open).stream()
                .map(HolidayResponse::of).toList());
    }

    private ClosureDayResponse mapToResponse(ClosureDay closureDay) {
        return ClosureDayResponse.builder()
                .id(closureDay.getId())
                .closureDate(closureDay.getClosureDate())
                .reason(closureDay.getReason())
                .createdAt(closureDay.getCreatedAt())
                .build();
    }
}
