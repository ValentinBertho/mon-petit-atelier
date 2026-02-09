package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.RepairOrderRequest;
import com.monpetitatelier.dto.response.RepairOrderLineResponse;
import com.monpetitatelier.dto.response.RepairOrderResponse;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.RepairOrderLine;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.RepairOrderService;
import com.monpetitatelier.service.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/repair-orders")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RepairOrderController {

    private final RepairOrderService repairOrderService;
    private final ClientService clientService;
    private final VehicleService vehicleService;

    @GetMapping
    public ResponseEntity<Page<RepairOrderResponse>> listRepairOrders(@PathVariable UUID garageId,
                                                                      @RequestParam(defaultValue = "0") int page,
                                                                      @RequestParam(defaultValue = "20") int size) {
        Page<RepairOrder> orders = repairOrderService.getRepairOrders(garageId, PageRequest.of(page, size));
        Page<RepairOrderResponse> responses = orders.map(this::mapToResponse);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<RepairOrderResponse> getRepairOrder(@PathVariable UUID garageId,
                                                              @PathVariable UUID id) {
        RepairOrder order = repairOrderService.getRepairOrderById(id, garageId);
        return ResponseEntity.ok(mapToResponse(order));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<RepairOrderResponse> createRepairOrder(@PathVariable UUID garageId,
                                                                  @Valid @RequestBody RepairOrderRequest request) {
        RepairOrder order = RepairOrder.builder()
                .description(request.getDescription())
                .notes(request.getNotes())
                .laborHours(request.getLaborHours())
                .hourlyRate(request.getHourlyRate())
                .status(RepairOrderStatus.DRAFT)
                .build();

        if (request.getClientId() != null) {
            order.setClient(clientService.getClientById(request.getClientId(), garageId));
        }
        if (request.getVehicleId() != null) {
            order.setVehicle(vehicleService.getVehicleById(request.getVehicleId(), garageId));
        }

        if (request.getLines() != null) {
            List<RepairOrderLine> lines = request.getLines().stream()
                    .map(lineReq -> RepairOrderLine.builder()
                            .description(lineReq.getDescription())
                            .quantity(lineReq.getQuantity())
                            .unitPrice(lineReq.getUnitPrice())
                            .totalPrice(lineReq.getUnitPrice().multiply(java.math.BigDecimal.valueOf(lineReq.getQuantity())))
                            .lineType(lineReq.getLineType())
                            .repairOrder(order)
                            .build())
                    .collect(Collectors.toList());
            order.setLines(lines);
        }

        RepairOrder saved = repairOrderService.createRepairOrder(garageId, order);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<RepairOrderResponse> updateRepairOrder(@PathVariable UUID garageId,
                                                                  @PathVariable UUID id,
                                                                  @Valid @RequestBody RepairOrderRequest request) {
        RepairOrder order = RepairOrder.builder()
                .description(request.getDescription())
                .notes(request.getNotes())
                .laborHours(request.getLaborHours())
                .hourlyRate(request.getHourlyRate())
                .build();

        if (request.getLines() != null) {
            List<RepairOrderLine> lines = request.getLines().stream()
                    .map(lineReq -> RepairOrderLine.builder()
                            .description(lineReq.getDescription())
                            .quantity(lineReq.getQuantity())
                            .unitPrice(lineReq.getUnitPrice())
                            .totalPrice(lineReq.getUnitPrice().multiply(java.math.BigDecimal.valueOf(lineReq.getQuantity())))
                            .lineType(lineReq.getLineType())
                            .build())
                    .collect(Collectors.toList());
            order.setLines(lines);
        }

        RepairOrder updated = repairOrderService.updateRepairOrder(id, garageId, order);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<RepairOrderResponse> updateStatus(@PathVariable UUID garageId,
                                                            @PathVariable UUID id,
                                                            @RequestParam RepairOrderStatus status) {
        RepairOrder order = repairOrderService.updateStatus(id, garageId, status);
        return ResponseEntity.ok(mapToResponse(order));
    }

    private RepairOrderResponse mapToResponse(RepairOrder order) {
        List<RepairOrderLineResponse> lineResponses = order.getLines() != null
                ? order.getLines().stream()
                        .map(this::mapToLineResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        return RepairOrderResponse.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .status(order.getStatus().name())
                .description(order.getDescription())
                .notes(order.getNotes())
                .laborHours(order.getLaborHours())
                .hourlyRate(order.getHourlyRate())
                .totalParts(order.getTotalParts())
                .totalLabor(order.getTotalLabor())
                .totalAmount(order.getTotalAmount())
                .clientFullName(order.getClient() != null
                        ? order.getClient().getFirstName() + " " + order.getClient().getLastName()
                        : null)
                .vehicleInfo(order.getVehicle() != null
                        ? order.getVehicle().getBrand() + " " + order.getVehicle().getModel()
                                + " - " + order.getVehicle().getRegistrationNumber()
                        : null)
                .mechanicFullName(order.getMechanic() != null
                        ? order.getMechanic().getFirstName() + " " + order.getMechanic().getLastName()
                        : null)
                .lines(lineResponses)
                .createdAt(order.getCreatedAt())
                .build();
    }

    private RepairOrderLineResponse mapToLineResponse(RepairOrderLine line) {
        return RepairOrderLineResponse.builder()
                .id(line.getId())
                .description(line.getDescription())
                .quantity(line.getQuantity())
                .unitPrice(line.getUnitPrice())
                .totalPrice(line.getTotalPrice())
                .lineType(line.getLineType())
                .build();
    }
}
