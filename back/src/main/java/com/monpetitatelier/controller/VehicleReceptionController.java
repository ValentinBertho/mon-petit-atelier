package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.VehicleReceptionRequest;
import com.monpetitatelier.dto.response.VehicleReceptionResponse;
import com.monpetitatelier.service.VehicleReceptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/vehicle-receptions")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class VehicleReceptionController {

    private final VehicleReceptionService vehicleReceptionService;

    @PostMapping
    public ResponseEntity<VehicleReceptionResponse> create(@PathVariable UUID garageId,
                                                            @Valid @RequestBody VehicleReceptionRequest request) {
        VehicleReceptionResponse response = vehicleReceptionService.create(garageId, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/vehicle/{vehicleId}")
    public ResponseEntity<List<VehicleReceptionResponse>> getByVehicle(@PathVariable UUID garageId,
                                                                        @PathVariable UUID vehicleId) {
        List<VehicleReceptionResponse> responses = vehicleReceptionService.getByVehicle(garageId, vehicleId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/repair-order/{repairOrderId}")
    public ResponseEntity<List<VehicleReceptionResponse>> getByRepairOrder(@PathVariable UUID garageId,
                                                                            @PathVariable UUID repairOrderId) {
        List<VehicleReceptionResponse> responses = vehicleReceptionService.getByRepairOrder(garageId, repairOrderId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleReceptionResponse> getById(@PathVariable UUID garageId,
                                                             @PathVariable UUID id) {
        VehicleReceptionResponse response = vehicleReceptionService.getById(garageId, id);
        return ResponseEntity.ok(response);
    }
}
