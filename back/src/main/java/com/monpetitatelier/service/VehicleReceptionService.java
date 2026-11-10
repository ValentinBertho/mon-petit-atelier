package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.VehicleReceptionRequest;
import com.monpetitatelier.dto.response.VehicleReceptionResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.ReceptionItemStatus;
import com.monpetitatelier.entity.enums.ReceptionType;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VehicleReceptionService {

    private final VehicleReceptionRepository receptionRepository;
    private final GarageRepository garageRepository;
    private final VehicleRepository vehicleRepository;
    private final ClientRepository clientRepository;
    private final RepairOrderRepository repairOrderRepository;

    @Transactional
    public VehicleReceptionResponse create(UUID garageId, VehicleReceptionRequest request) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        Vehicle vehicle = vehicleRepository.findByIdAndGarageId(request.getVehicleId(), garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", request.getVehicleId()));

        Client client = clientRepository.findByIdAndGarageId(request.getClientId(), garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", request.getClientId()));

        RepairOrder repairOrder = null;
        if (request.getRepairOrderId() != null) {
            repairOrder = repairOrderRepository.findByIdAndGarageId(request.getRepairOrderId(), garageId)
                    .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", request.getRepairOrderId()));
        }

        VehicleReception reception = VehicleReception.builder()
                .garage(garage)
                .vehicle(vehicle)
                .client(client)
                .repairOrder(repairOrder)
                .type(ReceptionType.valueOf(request.getType()))
                .mileage(request.getMileage())
                .fuelLevel(request.getFuelLevel())
                .notes(request.getNotes())
                .performedBy(request.getPerformedBy())
                .performedAt(LocalDateTime.now())
                .build();

        if (request.getItems() != null) {
            for (VehicleReceptionRequest.ItemRequest itemReq : request.getItems()) {
                VehicleReceptionItem item = VehicleReceptionItem.builder()
                        .reception(reception)
                        .category(itemReq.getCategory())
                        .label(itemReq.getLabel())
                        .status(ReceptionItemStatus.valueOf(itemReq.getStatus()))
                        .notes(itemReq.getNotes())
                        .photoUrl(itemReq.getPhotoUrl())
                        .build();
                reception.getItems().add(item);
            }
        }

        VehicleReception saved = receptionRepository.save(reception);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<VehicleReceptionResponse> getByVehicle(UUID garageId, UUID vehicleId) {
        return receptionRepository.findByGarageIdAndVehicleIdOrderByCreatedAtDesc(garageId, vehicleId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<VehicleReceptionResponse> getByRepairOrder(UUID garageId, UUID repairOrderId) {
        return receptionRepository.findByRepairOrderId(repairOrderId)
                .stream()
                .filter(r -> r.getGarage().getId().equals(garageId))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public VehicleReceptionResponse getById(UUID garageId, UUID receptionId) {
        VehicleReception reception = receptionRepository.findByIdAndGarageId(receptionId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleReception", "id", receptionId));
        return toResponse(reception);
    }

    @Transactional(readOnly = true)
    public VehicleReception getEntityById(UUID garageId, UUID receptionId) {
        VehicleReception reception = receptionRepository.findByIdAndGarageId(receptionId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleReception", "id", receptionId));
        // Force initialization of lazy associations needed for PDF generation
        reception.getItems().size();
        if (reception.getGarage() != null) reception.getGarage().getName();
        if (reception.getVehicle() != null) reception.getVehicle().getBrand();
        if (reception.getClient() != null) reception.getClient().getFirstName();
        if (reception.getRepairOrder() != null) reception.getRepairOrder().getOrderNumber();
        return reception;
    }

    @Transactional(readOnly = true)
    public List<VehicleReceptionResponse> getByClients(java.util.Collection<UUID> clientIds) {
        return receptionRepository.findByClientIdIn(clientIds)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public VehicleReceptionResponse toResponseDto(VehicleReception reception) {
        return toResponse(reception);
    }

    @Transactional
    public VehicleReceptionResponse update(UUID garageId, UUID receptionId, VehicleReceptionRequest request) {
        VehicleReception reception = receptionRepository.findByIdAndGarageId(receptionId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleReception", "id", receptionId));

        if (!reception.getVehicle().getId().equals(request.getVehicleId())) {
            Vehicle vehicle = vehicleRepository.findByIdAndGarageId(request.getVehicleId(), garageId)
                    .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", request.getVehicleId()));
            reception.setVehicle(vehicle);
        }

        if (!reception.getClient().getId().equals(request.getClientId())) {
            Client client = clientRepository.findByIdAndGarageId(request.getClientId(), garageId)
                    .orElseThrow(() -> new ResourceNotFoundException("Client", "id", request.getClientId()));
            reception.setClient(client);
        }

        if (request.getRepairOrderId() != null) {
            if (reception.getRepairOrder() == null
                    || !reception.getRepairOrder().getId().equals(request.getRepairOrderId())) {
                RepairOrder repairOrder = repairOrderRepository.findByIdAndGarageId(request.getRepairOrderId(), garageId)
                        .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", request.getRepairOrderId()));
                reception.setRepairOrder(repairOrder);
            }
        } else {
            reception.setRepairOrder(null);
        }

        reception.setType(ReceptionType.valueOf(request.getType()));
        reception.setMileage(request.getMileage());
        reception.setFuelLevel(request.getFuelLevel());
        reception.setNotes(request.getNotes());
        reception.setPerformedBy(request.getPerformedBy());

        // Replace items (orphanRemoval handles cleanup)
        reception.getItems().clear();
        if (request.getItems() != null) {
            for (VehicleReceptionRequest.ItemRequest itemReq : request.getItems()) {
                VehicleReceptionItem item = VehicleReceptionItem.builder()
                        .reception(reception)
                        .category(itemReq.getCategory())
                        .label(itemReq.getLabel())
                        .status(ReceptionItemStatus.valueOf(itemReq.getStatus()))
                        .notes(itemReq.getNotes())
                        .photoUrl(itemReq.getPhotoUrl())
                        .build();
                reception.getItems().add(item);
            }
        }

        VehicleReception saved = receptionRepository.save(reception);
        return toResponse(saved);
    }

    @Transactional
    public void delete(UUID garageId, UUID receptionId) {
        VehicleReception reception = receptionRepository.findByIdAndGarageId(receptionId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("VehicleReception", "id", receptionId));
        receptionRepository.delete(reception);
    }

    private VehicleReceptionResponse toResponse(VehicleReception reception) {
        String vehicleInfo = null;
        if (reception.getVehicle() != null) {
            Vehicle v = reception.getVehicle();
            vehicleInfo = (v.getRegistrationNumber() != null ? v.getRegistrationNumber() + " " : "")
                    + (v.getBrand() != null ? v.getBrand() : "")
                    + (v.getModel() != null ? " " + v.getModel() : "");
            vehicleInfo = vehicleInfo.trim();
        }

        String clientFullName = null;
        if (reception.getClient() != null) {
            Client c = reception.getClient();
            clientFullName = (c.getFirstName() != null ? c.getFirstName() : "")
                    + " " + (c.getLastName() != null ? c.getLastName() : "");
            clientFullName = clientFullName.trim();
        }

        List<VehicleReceptionResponse.ItemResponse> itemResponses = reception.getItems() != null
                ? reception.getItems().stream().map(this::toItemResponse).collect(Collectors.toList())
                : Collections.emptyList();

        return VehicleReceptionResponse.builder()
                .id(reception.getId())
                .vehicleId(reception.getVehicle().getId())
                .clientId(reception.getClient().getId())
                .repairOrderId(reception.getRepairOrder() != null ? reception.getRepairOrder().getId() : null)
                .type(reception.getType().name())
                .mileage(reception.getMileage())
                .fuelLevel(reception.getFuelLevel())
                .notes(reception.getNotes())
                .performedBy(reception.getPerformedBy())
                .performedAt(reception.getPerformedAt())
                .createdAt(reception.getCreatedAt())
                .vehicleInfo(vehicleInfo)
                .clientFullName(clientFullName)
                .items(itemResponses)
                .build();
    }

    private VehicleReceptionResponse.ItemResponse toItemResponse(VehicleReceptionItem item) {
        return VehicleReceptionResponse.ItemResponse.builder()
                .id(item.getId())
                .category(item.getCategory())
                .label(item.getLabel())
                .status(item.getStatus().name())
                .notes(item.getNotes())
                .photoUrl(item.getPhotoUrl())
                .build();
    }
}
