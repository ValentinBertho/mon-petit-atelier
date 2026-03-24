package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.RepairOrderLine;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RepairOrderService {

    private final RepairOrderRepository repairOrderRepository;
    private final GarageRepository garageRepository;
    private final VehicleRepository vehicleRepository;

    @Lazy
    @Autowired
    private RepairOrderService self;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    public RepairOrder createRepairOrder(UUID garageId, RepairOrder order) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        order.setGarage(garage);
        order.setStatus(RepairOrderStatus.DRAFT);
        calculateTotals(order);

        // Propagate vehicle fields if provided
        if (order.getVehicle() != null) {
            updateVehicleFromOrder(order);
        }

        final int maxRetries = 5;
        for (int attempt = 0; attempt < maxRetries; attempt++) {
            try {
                // Each attempt runs in its own transaction so a failed attempt
                // does not leave the connection in an aborted state for the retry.
                return self.saveWithGeneratedNumber(garageId, order);
            } catch (DataIntegrityViolationException ex) {
                if (!isOrderNumberUniqueViolation(ex) || attempt == maxRetries - 1) {
                    throw ex;
                }
            }
        }

        throw new IllegalStateException("Unable to generate a unique repair order number");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RepairOrder saveWithGeneratedNumber(UUID garageId, RepairOrder order) {
        order.setOrderNumber(generateOrderNumber(garageId));
        return repairOrderRepository.saveAndFlush(order);
    }

    @Transactional
    public void deleteRepairOrder(UUID id, UUID garageId) {
        RepairOrder order = getRepairOrderById(id, garageId);
        repairOrderRepository.delete(order);
    }

    public RepairOrder getRepairOrderById(UUID id, UUID garageId) {
        return repairOrderRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", id));
    }

    public Page<RepairOrder> getRepairOrders(UUID garageId, Pageable pageable) {
        return repairOrderRepository.findByGarageId(garageId, pageable);
    }

    @Transactional
    public RepairOrder updateRepairOrder(UUID id, UUID garageId, RepairOrder updates) {
        RepairOrder order = getRepairOrderById(id, garageId);

        if (order.getStatus() == RepairOrderStatus.INVOICED || order.getStatus() == RepairOrderStatus.CANCELLED) {
            throw new BadRequestException("Impossible de modifier un OR facturé ou annulé");
        }

        if (updates.getDescription() != null) {
            order.setDescription(updates.getDescription());
        }
        if (updates.getNotes() != null) {
            order.setNotes(updates.getNotes());
        }
        if (updates.getLaborHours() != null) {
            order.setLaborHours(updates.getLaborHours());
        }
        if (updates.getHourlyRate() != null) {
            order.setHourlyRate(updates.getHourlyRate());
        }
        if (updates.getMileageAtEntry() != null) {
            order.setMileageAtEntry(updates.getMileageAtEntry());
        }
        if (updates.getNextMotDate() != null) {
            order.setNextMotDate(updates.getNextMotDate());
        }
        if (updates.getNextServiceDate() != null) {
            order.setNextServiceDate(updates.getNextServiceDate());
        }

        // Propagate vehicle fields after updating the OR
        if (order.getVehicle() != null) {
            updateVehicleFromOrder(order);
        }

        if (updates.getLines() != null && !updates.getLines().isEmpty()) {
            order.getLines().clear();
            for (RepairOrderLine line : updates.getLines()) {
                line.setRepairOrder(order);
                order.getLines().add(line);
            }
        }

        calculateTotals(order);
        return repairOrderRepository.save(order);
    }

    @Transactional
    public RepairOrder updateStatus(UUID id, UUID garageId, RepairOrderStatus status, String clientSignatureDataUrl) {
        RepairOrder order = getRepairOrderById(id, garageId);
        if (status == RepairOrderStatus.IN_PROGRESS && clientSignatureDataUrl != null && !clientSignatureDataUrl.isBlank()) {
            order.setClientSignatureUrl(clientSignatureDataUrl);
        }
        order.setStatus(status);
        return repairOrderRepository.save(order);
    }

    public void calculateTotals(RepairOrder order) {
        BigDecimal totalParts = BigDecimal.ZERO;
        BigDecimal totalLabor = BigDecimal.ZERO;

        if (order.getLines() != null) {
            for (RepairOrderLine line : order.getLines()) {
                BigDecimal lineTotal = line.getTotalTtc() != null ? line.getTotalTtc() : line.getTotalPrice();
                if (lineTotal != null) {
                    if ("PART".equalsIgnoreCase(line.getLineType())) {
                        totalParts = totalParts.add(lineTotal);
                    } else if ("LABOR".equalsIgnoreCase(line.getLineType())) {
                        totalLabor = totalLabor.add(lineTotal);
                    } else {
                        totalParts = totalParts.add(lineTotal);
                    }
                }
            }
        }

        // Also compute labor from hours and rate if provided
        if (order.getLaborHours() != null && order.getHourlyRate() != null) {
            totalLabor = totalLabor.add(order.getLaborHours().multiply(order.getHourlyRate()));
        }

        order.setTotalParts(totalParts);
        order.setTotalLabor(totalLabor);
        order.setTotalAmount(totalParts.add(totalLabor));
    }

    private boolean isOrderNumberUniqueViolation(DataIntegrityViolationException ex) {
        String message = ex.getMessage();
        return message != null && message.toLowerCase(Locale.ROOT).contains("repair_orders_order_number_key");
    }

    private String generateOrderNumber(UUID garageId) {
        String datePart = LocalDate.now().format(DATE_FORMAT);
        String pattern = "OR-" + datePart + "%";

        List<String> existingNumbers = repairOrderRepository.findOrderNumbersByGarageIdAndPattern(garageId, pattern);

        int maxSequence = 0;
        for (String number : existingNumbers) {
            try {
                String sequencePart = number.substring(number.lastIndexOf('-') + 1);
                int sequence = Integer.parseInt(sequencePart);
                maxSequence = Math.max(maxSequence, sequence);
            } catch (Exception e) {
                // Ignore malformed numbers
            }
        }

        int nextSequence = maxSequence + 1;
        return String.format("OR-%s-%04d", datePart, nextSequence);
    }

    /**
     * Propagates mileage, next CT date, and next service date from the OR to the vehicle.
     * Only updates a field when a non-null value is present on the order.
     */
    @Transactional
    public RepairOrder duplicateRepairOrder(UUID id, UUID garageId) {
        RepairOrder original = getRepairOrderById(id, garageId);

        RepairOrder copy = RepairOrder.builder()
                .garage(original.getGarage())
                .client(original.getClient())
                .vehicle(original.getVehicle())
                .mechanic(original.getMechanic())
                .status(RepairOrderStatus.DRAFT)
                .description(original.getDescription())
                .notes(original.getNotes())
                .laborHours(original.getLaborHours())
                .hourlyRate(original.getHourlyRate())
                .build();

        if (original.getLines() != null) {
            for (RepairOrderLine line : original.getLines()) {
                RepairOrderLine newLine = RepairOrderLine.builder()
                        .description(line.getDescription())
                        .quantity(line.getQuantity())
                        .unitPrice(line.getUnitPrice())
                        .tvaRate(line.getTvaRate())
                        .totalHt(line.getTotalHt())
                        .totalTtc(line.getTotalTtc())
                        .totalPrice(line.getTotalPrice())
                        .lineType(line.getLineType())
                        .repairOrder(copy)
                        .build();
                copy.getLines().add(newLine);
            }
        }

        return createRepairOrder(garageId, copy);
    }

    private void updateVehicleFromOrder(RepairOrder order) {
        Vehicle vehicle = order.getVehicle();
        boolean changed = false;

        if (order.getMileageAtEntry() != null) {
            vehicle.setMileage(order.getMileageAtEntry());
            changed = true;
        }
        if (order.getNextMotDate() != null) {
            vehicle.setNextMotDate(order.getNextMotDate());
            changed = true;
        }
        if (order.getNextServiceDate() != null) {
            vehicle.setNextServiceDate(order.getNextServiceDate());
            changed = true;
        }
        if (changed) {
            vehicleRepository.save(vehicle);
        }
    }
}
