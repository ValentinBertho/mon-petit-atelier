package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.VehicleRequest;
import com.monpetitatelier.dto.response.VehicleResponse;
import com.monpetitatelier.dto.response.RepairOrderResponse;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/vehicles")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VehicleController {

    private final VehicleService vehicleService;
    private final RepairOrderRepository repairOrderRepository;
    private final GarageRepository garageRepository;

    @GetMapping
    public ResponseEntity<List<VehicleResponse>> listVehicles(@PathVariable UUID garageId) {
        List<Vehicle> vehicles = vehicleService.getVehiclesByGarage(garageId);
        List<VehicleResponse> responses = vehicles.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleResponse> getVehicle(@PathVariable UUID garageId,
                                                      @PathVariable UUID id) {
        Vehicle vehicle = vehicleService.getVehicleById(id, garageId);
        return ResponseEntity.ok(mapToResponse(vehicle));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<VehicleResponse> createVehicle(@PathVariable UUID garageId,
                                                         @Valid @RequestBody VehicleRequest request) {

        Optional<Garage> garage = garageRepository.findByid(garageId);

        if(garage.isPresent()){
            switch (garage.get().getGarageType()) {
                case CYCLE -> {
                    request.setVehicleType(VehicleType.CYCLE);
                }
                default -> {
                    request.setVehicleType(VehicleType.AUTO);
                }
            }
        }

        Vehicle vehicle = Vehicle.builder()
                .registrationNumber(request.getRegistrationNumber())
                .vehicleType(request.getVehicleType())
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
    @Transactional
    public ResponseEntity<VehicleResponse> updateVehicle(@PathVariable UUID garageId,
                                                         @PathVariable UUID id,
                                                         @Valid @RequestBody VehicleRequest request) {

        Optional<Garage> garage = garageRepository.findByid(garageId);

        if(garage.isPresent()){
            switch (garage.get().getGarageType()) {
                case CYCLE -> {
                    request.setVehicleType(VehicleType.CYCLE);
                }
                default -> {
                    request.setVehicleType(VehicleType.AUTO);
                }
            }
        }

        Vehicle vehicle = Vehicle.builder()
                .registrationNumber(request.getRegistrationNumber())
                .vehicleType(request.getVehicleType())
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

        Vehicle updated = vehicleService.updateVehicle(id, garageId, vehicle);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteVehicle(@PathVariable UUID garageId,
                                              @PathVariable UUID id) {
        vehicleService.deleteVehicle(id, garageId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<VehicleResponse>> getVehiclesByClient(@PathVariable UUID garageId,
                                                                     @PathVariable UUID clientId) {
        List<Vehicle> vehicles = vehicleService.getVehiclesByClient(clientId);
        List<VehicleResponse> responses = vehicles.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{vehicleId}/repair-orders")
    public ResponseEntity<List<RepairOrderResponse>> getVehicleRepairOrders(@PathVariable UUID garageId,
                                                                             @PathVariable UUID vehicleId) {
        List<RepairOrder> repairOrders = repairOrderRepository.findByVehicleIdAndGarageIdOrderByCreatedAtDesc(vehicleId, garageId);
        List<RepairOrderResponse> responses = repairOrders.stream()
                .map(this::mapToRepairOrderResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    private VehicleResponse mapToResponse(Vehicle vehicle) {
        return VehicleResponse.builder()
                .id(vehicle.getId())
                .registrationNumber(vehicle.getRegistrationNumber())
                .vehicleType(vehicle.getVehicleType())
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

    private RepairOrderResponse mapToRepairOrderResponse(RepairOrder ro) {
        return RepairOrderResponse.builder()
                .id(ro.getId())
                .orderNumber(ro.getOrderNumber())
                .status(ro.getStatus().name())
                .description(ro.getDescription())
                .laborHours(ro.getLaborHours())
                .hourlyRate(ro.getHourlyRate())
                .totalParts(ro.getTotalParts())
                .totalLabor(ro.getTotalLabor())
                .totalAmount(ro.getTotalAmount())
                .clientFullName(ro.getClient() != null ? ro.getClient().getFirstName() + " " + ro.getClient().getLastName() : null)
                .vehicleInfo(ro.getVehicle() != null ? ro.getVehicle().getBrand() + " " + ro.getVehicle().getModel() + " - " + ro.getVehicle().getRegistrationNumber() : null)
                .createdAt(ro.getCreatedAt())
                .build();
    }
}
