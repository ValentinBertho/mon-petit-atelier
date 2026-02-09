package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.VehicleRequest;
import com.monpetitatelier.dto.response.VehicleResponse;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;

    @GetMapping
    public ResponseEntity<List<VehicleResponse>> listVehicles(@PathVariable UUID garageId) {
        List<Vehicle> vehicles = vehicleService.getVehiclesByGarageId(garageId);
        List<VehicleResponse> responses = vehicles.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleResponse> getVehicle(@PathVariable UUID garageId,
                                                      @PathVariable UUID id) {
        Vehicle vehicle = vehicleService.getVehicleById(garageId, id);
        return ResponseEntity.ok(mapToResponse(vehicle));
    }

    @PostMapping
    public ResponseEntity<VehicleResponse> createVehicle(@PathVariable UUID garageId,
                                                         @Valid @RequestBody VehicleRequest request) {
        Vehicle vehicle = Vehicle.builder()
                .registrationNumber(request.getRegistrationNumber())
                .brand(request.getBrand())
                .model(request.getModel())
                .year(request.getYear())
                .vin(request.getVin())
                .fuelType(request.getFuelType())
                .mileage(request.getMileage())
                .nextMotDate(request.getNextMotDate())
                .nextServiceDate(request.getNextServiceDate())
                .notes(request.getNotes())
                .build();

        Vehicle saved = vehicleService.createVehicle(garageId, vehicle, request.getClientId());
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PutMapping("/{id}")
    public ResponseEntity<VehicleResponse> updateVehicle(@PathVariable UUID garageId,
                                                         @PathVariable UUID id,
                                                         @Valid @RequestBody VehicleRequest request) {
        Vehicle vehicle = Vehicle.builder()
                .registrationNumber(request.getRegistrationNumber())
                .brand(request.getBrand())
                .model(request.getModel())
                .year(request.getYear())
                .vin(request.getVin())
                .fuelType(request.getFuelType())
                .mileage(request.getMileage())
                .nextMotDate(request.getNextMotDate())
                .nextServiceDate(request.getNextServiceDate())
                .notes(request.getNotes())
                .build();

        Vehicle updated = vehicleService.updateVehicle(garageId, id, vehicle);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteVehicle(@PathVariable UUID garageId,
                                              @PathVariable UUID id) {
        vehicleService.deleteVehicle(garageId, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<VehicleResponse>> getVehiclesByClient(@PathVariable UUID garageId,
                                                                     @PathVariable UUID clientId) {
        List<Vehicle> vehicles = vehicleService.getVehiclesByClientId(garageId, clientId);
        List<VehicleResponse> responses = vehicles.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    private VehicleResponse mapToResponse(Vehicle vehicle) {
        return VehicleResponse.builder()
                .id(vehicle.getId())
                .registrationNumber(vehicle.getRegistrationNumber())
                .brand(vehicle.getBrand())
                .model(vehicle.getModel())
                .year(vehicle.getYear())
                .vin(vehicle.getVin())
                .fuelType(vehicle.getFuelType())
                .mileage(vehicle.getMileage())
                .nextMotDate(vehicle.getNextMotDate())
                .nextServiceDate(vehicle.getNextServiceDate())
                .notes(vehicle.getNotes())
                .clientId(vehicle.getClient() != null ? vehicle.getClient().getId() : null)
                .clientFullName(vehicle.getClient() != null
                        ? vehicle.getClient().getFirstName() + " " + vehicle.getClient().getLastName()
                        : null)
                .createdAt(vehicle.getCreatedAt())
                .build();
    }
}
