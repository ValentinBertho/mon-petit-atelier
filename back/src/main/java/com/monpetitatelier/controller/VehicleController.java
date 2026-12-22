package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.VehicleRequest;
import com.monpetitatelier.dto.response.RepairOrderResponse;
import com.monpetitatelier.dto.response.VehicleResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/vehicles")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class VehicleController {

    private final VehicleService vehicleService;
    private final RepairOrderRepository repairOrderRepository;
    private final AppointmentRepository appointmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final GarageRepository garageRepository;
    private final com.monpetitatelier.service.VehicleHealthService vehicleHealthService;

    @GetMapping
    public ResponseEntity<Page<VehicleResponse>> listVehicles(@PathVariable UUID garageId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        Page<Vehicle> vehicles = vehicleService.getVehiclesByGarage(garageId, PageRequest.of(page, size));
        return ResponseEntity.ok(vehicles.map(this::mapToResponse));
    }

    /**
     * Recherche libre dans le parc. {@code plate} reste accepté pour la recherche par plaque du
     * tableau de bord ; {@code q} élargit au VIN, à la marque, au modèle et au nom du client —
     * ces critères étaient filtrés dans le navigateur tant que la liste arrivait entière.
     */
    @GetMapping("/search")
    public ResponseEntity<List<VehicleResponse>> searchVehicles(
            @PathVariable UUID garageId,
            @RequestParam(name = "plate", required = false, defaultValue = "") String plate,
            @RequestParam(name = "q", required = false, defaultValue = "") String q) {
        List<Vehicle> vehicles;
        if (!q.isBlank()) {
            vehicles = vehicleService.search(garageId, q);
        } else if (!plate.isBlank()) {
            vehicles = vehicleService.searchByPlate(garageId, plate);
        } else {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(vehicles.stream().map(this::mapToResponse).collect(Collectors.toList()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleResponse> getVehicle(@PathVariable UUID garageId, @PathVariable UUID id) {
        Vehicle vehicle = vehicleService.getVehicleById(id, garageId);
        return ResponseEntity.ok(mapToResponse(vehicle));
    }

    @GetMapping("/{vehicleId}/history")
    public ResponseEntity<Map<String, Object>> getVehicleHistory(@PathVariable UUID garageId, @PathVariable UUID vehicleId,
                                                                 org.springframework.security.core.Authentication authentication) {
        // Factures et montants sont réservés au gérant : le mécanicien voit les RDV et les OR.
        boolean finance = com.monpetitatelier.security.GarageAccessValidator.canSeeFinance(authentication);
        List<Appointment> appointments = appointmentRepository.findByGarageIdAndVehicleIdOrderByStartTimeDesc(garageId, vehicleId);
        List<RepairOrder> repairOrders = repairOrderRepository.findByVehicleIdAndGarageIdOrderByCreatedAtDesc(vehicleId, garageId);
        List<Invoice> invoices = finance
                ? invoiceRepository.findByGarageIdAndRepairOrderVehicleIdOrderByIssueDateDesc(garageId, vehicleId)
                : List.of();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("appointments", appointments.stream().map(a -> {
            java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("id", a.getId());
            map.put("date", a.getStartTime());
            map.put("status", a.getStatus().name());
            map.put("notes", a.getNotes() == null ? "" : a.getNotes());
            map.put("clientNotes", a.getClientNotes() == null ? "" : a.getClientNotes());
            map.put("service", a.getService() != null && a.getService().getName() != null ? a.getService().getName() : "");
            return map;
        }).toList());
        response.put("repairOrders", repairOrders.stream().map(ro -> {
            java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("id", ro.getId());
            map.put("orderNumber", ro.getOrderNumber());
            map.put("createdAt", ro.getCreatedAt());
            map.put("status", ro.getStatus().name());
            map.put("description", ro.getDescription() == null ? "" : ro.getDescription());
            map.put("notes", ro.getNotes() == null ? "" : ro.getNotes());
            if (finance) map.put("totalAmount", ro.getTotalAmount() == null ? 0 : ro.getTotalAmount());
            if (ro.getMileageAtEntry() != null) map.put("mileageAtEntry", ro.getMileageAtEntry());
            return map;
        }).toList());
        response.put("invoices", invoices.stream().map(inv -> {
            java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("id", inv.getId());
            map.put("invoiceNumber", inv.getInvoiceNumber() == null ? "" : inv.getInvoiceNumber());
            map.put("issueDate", inv.getIssueDate());
            map.put("status", inv.getStatus().name());
            map.put("totalTtc", inv.getTotalTtc() == null ? 0 : inv.getTotalTtc());
            map.put("notes", inv.getNotes() == null ? "" : inv.getNotes());
            return map;
        }).toList());

        return ResponseEntity.ok(response);
    }

    /** Carnet de santé : points d'inspection à suivre et historique du kilométrage. */
    @GetMapping("/{vehicleId}/health")
    public ResponseEntity<com.monpetitatelier.dto.response.VehicleHealthResponse> getVehicleHealth(
            @PathVariable UUID garageId, @PathVariable UUID vehicleId) {
        return ResponseEntity.ok(vehicleHealthService.getHealth(garageId, vehicleId));
    }

    /** Marque traité un point d'inspection (réparé ailleurs, contrôlé sans suite…). */
    @PatchMapping("/{vehicleId}/health/findings/{itemId}/resolve")
    @Transactional
    public ResponseEntity<Void> resolveHealthFinding(@PathVariable UUID garageId, @PathVariable UUID vehicleId,
                                                     @PathVariable UUID itemId,
                                                     @RequestBody(required = false) Map<String, String> body) {
        vehicleHealthService.resolveFinding(garageId, vehicleId, itemId, body == null ? null : body.get("note"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<VehicleResponse> createVehicle(@PathVariable UUID garageId, @Valid @RequestBody VehicleRequest request) {
        Optional<Garage> garage = garageRepository.findByid(garageId);
        garage.ifPresent(g -> request.setVehicleType(VehicleService.resolveVehicleType(g, request.getVehicleType())));

        Vehicle vehicle = Vehicle.builder()
                .registrationNumber(request.getRegistrationNumber())
                .vehicleType(request.getVehicleType())
                .serialNumber(request.getSerialNumber())
                .bikeType(request.getVehicleType() == VehicleType.CYCLE ? request.getBikeType() : null)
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
        VehicleService.validateIdentification(vehicle);

        VehicleService.VehicleCreationResult result = vehicleService.createVehicle(garageId, vehicle, request.getClientId());
        VehicleResponse response = mapToResponse(result.vehicle());
        response.setWasExisting(result.wasExisting());
        HttpStatus status = result.wasExisting() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<VehicleResponse> updateVehicle(@PathVariable UUID garageId, @PathVariable UUID id,
                                                         @Valid @RequestBody VehicleRequest request) {
        Optional<Garage> garage = garageRepository.findByid(garageId);
        garage.ifPresent(g -> request.setVehicleType(VehicleService.resolveVehicleType(g, request.getVehicleType())));

        Vehicle vehicle = Vehicle.builder()
                .registrationNumber(request.getRegistrationNumber())
                .vehicleType(request.getVehicleType())
                .serialNumber(request.getSerialNumber())
                .bikeType(request.getVehicleType() == VehicleType.CYCLE ? request.getBikeType() : null)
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
        VehicleService.validateIdentification(vehicle);

        Vehicle updated = vehicleService.updateVehicle(id, garageId, vehicle);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @PatchMapping("/{id}/archive")
    @Transactional
    public ResponseEntity<VehicleResponse> archiveVehicle(@PathVariable UUID garageId, @PathVariable UUID id) {
        Vehicle archived = vehicleService.archiveVehicle(id, garageId);
        return ResponseEntity.ok(mapToResponse(archived));
    }

    @PatchMapping("/{id}/restore")
    @Transactional
    public ResponseEntity<VehicleResponse> restoreVehicle(@PathVariable UUID garageId, @PathVariable UUID id) {
        Vehicle restored = vehicleService.restoreVehicle(id, garageId);
        return ResponseEntity.ok(mapToResponse(restored));
    }

    @GetMapping("/archived")
    public ResponseEntity<List<VehicleResponse>> listArchivedVehicles(@PathVariable UUID garageId) {
        List<Vehicle> vehicles = vehicleService.getArchivedVehicles(garageId);
        List<VehicleResponse> responses = vehicles.stream().map(this::mapToResponse).collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/client/{clientId}")
    public ResponseEntity<List<VehicleResponse>> getVehiclesByClient(@PathVariable UUID garageId, @PathVariable UUID clientId) {
        List<Vehicle> vehicles = vehicleService.getVehiclesByClient(clientId, garageId);
        List<VehicleResponse> responses = vehicles.stream().map(this::mapToResponse).collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{vehicleId}/repair-orders")
    public ResponseEntity<List<RepairOrderResponse>> getVehicleRepairOrders(@PathVariable UUID garageId, @PathVariable UUID vehicleId) {
        List<RepairOrder> repairOrders = repairOrderRepository.findByVehicleIdAndGarageIdOrderByCreatedAtDesc(vehicleId, garageId);
        List<RepairOrderResponse> responses = repairOrders.stream().map(this::mapToRepairOrderResponse).collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    private VehicleResponse mapToResponse(Vehicle vehicle) { /* unchanged mapping */
        return VehicleResponse.builder().id(vehicle.getId()).registrationNumber(vehicle.getRegistrationNumber())
                .vehicleType(vehicle.getVehicleType()).serialNumber(vehicle.getSerialNumber())
                .bikeType(vehicle.getBikeType()).displayLabel(vehicle.getDisplayLabel()).brand(vehicle.getBrand()).model(vehicle.getModel())
                .year(vehicle.getYear()).vin(vehicle.getVin()).fuelType(vehicle.getFuelType()).mileage(vehicle.getMileage())
                .nextMotDate(vehicle.getNextMotDate()).nextServiceDate(vehicle.getNextServiceDate()).notes(vehicle.getNotes())
                .clientId(vehicle.getClient() != null ? vehicle.getClient().getId() : null)
                .clientFullName(vehicle.getClient() != null ? vehicle.getClient().getFirstName() + " " + vehicle.getClient().getLastName() : null)
                .createdAt(vehicle.getCreatedAt())
                .archived(vehicle.isArchived())
                .archivedAt(vehicle.getArchivedAt())
                .build();
    }

    private RepairOrderResponse mapToRepairOrderResponse(RepairOrder ro) {
        return RepairOrderResponse.builder().id(ro.getId()).orderNumber(ro.getOrderNumber()).status(ro.getStatus().name())
                .description(ro.getDescription()).laborHours(ro.getLaborHours()).hourlyRate(ro.getHourlyRate())
                .totalParts(ro.getTotalParts()).totalLabor(ro.getTotalLabor()).totalAmount(ro.getTotalAmount())
                .mileageAtEntry(ro.getMileageAtEntry())
                .clientFullName(ro.getClient() != null ? ro.getClient().getFirstName() + " " + ro.getClient().getLastName() : null)
                .vehicleInfo(ro.getVehicle() != null ? ro.getVehicle().getDisplayLabel() : null)
                .createdAt(ro.getCreatedAt()).build();
    }
}
