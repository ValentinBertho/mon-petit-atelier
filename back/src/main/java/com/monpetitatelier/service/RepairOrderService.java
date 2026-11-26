package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.RepairOrderLine;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.VehicleRepository;
import com.monpetitatelier.util.AuditAction;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RepairOrderService {

    private final RepairOrderRepository repairOrderRepository;
    private final GarageRepository garageRepository;
    private final VehicleRepository vehicleRepository;
    private final AuditLogService auditLogService;

    @PersistenceContext
    private EntityManager entityManager;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Transactional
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

        RepairOrder saved = saveWithGeneratedNumber(garageId, order);
        log.info("[OR] Créé {} garage={}", saved.getOrderNumber(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.REPAIR_ORDER_CREATED, AuditAction.ENTITY_REPAIR_ORDER,
                saved.getId().toString(),
                String.format("OR %s créé (%s € TTC) — garage=%s",
                        saved.getOrderNumber(), saved.getTotalAmount(), garageId));
        return saved;
    }

    public RepairOrder saveWithGeneratedNumber(UUID garageId, RepairOrder order) {
        order.setOrderNumber(generateOrderNumber(garageId));
        return repairOrderRepository.saveAndFlush(order);
    }

    @Transactional
    public void deleteRepairOrder(UUID id, UUID garageId) {
        RepairOrder order = getRepairOrderById(id, garageId);
        String number = order.getOrderNumber();
        repairOrderRepository.delete(order);
        log.info("[OR] Supprimé id={} garage={}", id, garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.REPAIR_ORDER_DELETED, AuditAction.ENTITY_REPAIR_ORDER,
                id.toString(), String.format("OR %s supprimé — garage=%s", number, garageId));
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
        if (updates.getMileageAtExit() != null) {
            order.setMileageAtExit(updates.getMileageAtExit());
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
        RepairOrder saved = repairOrderRepository.save(order);
        log.info("[OR] Mis à jour {} garage={}", saved.getOrderNumber(), garageId);
        return saved;
    }

    /**
     * Allowed OR status transitions. INVOICED and CANCELLED are terminal: once an OR is invoiced
     * it cannot be reopened (its lines are locked, see {@link #updateRepairOrder}), preventing
     * edition of an already-billed order. INVOICED is reachable from any active working state
     * because invoicing can occur whatever the progress.
     */
    private static final java.util.Map<RepairOrderStatus, java.util.Set<RepairOrderStatus>> ALLOWED_OR_TRANSITIONS = java.util.Map.of(
            RepairOrderStatus.DRAFT, java.util.Set.of(RepairOrderStatus.PENDING, RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
            RepairOrderStatus.PENDING, java.util.Set.of(RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
            RepairOrderStatus.IN_PROGRESS, java.util.Set.of(RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
            RepairOrderStatus.WAITING_PARTS, java.util.Set.of(RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.COMPLETED, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
            RepairOrderStatus.COMPLETED, java.util.Set.of(RepairOrderStatus.IN_PROGRESS, RepairOrderStatus.WAITING_PARTS, RepairOrderStatus.INVOICED, RepairOrderStatus.CANCELLED),
            RepairOrderStatus.INVOICED, java.util.Set.of(),
            RepairOrderStatus.CANCELLED, java.util.Set.of()
    );

    @Transactional
    public RepairOrder updateStatus(UUID id, UUID garageId, RepairOrderStatus status, String clientSignatureDataUrl) {
        RepairOrder order = getRepairOrderById(id, garageId);
        RepairOrderStatus current = order.getStatus();
        if (current != status && !ALLOWED_OR_TRANSITIONS.getOrDefault(current, java.util.Set.of()).contains(status)) {
            throw new BadRequestException("Transition de statut interdite : " + current + " → " + status
                    + (current == RepairOrderStatus.INVOICED ? " (un OR facturé ne peut plus être modifié)" : ""));
        }
        if (status == RepairOrderStatus.IN_PROGRESS && clientSignatureDataUrl != null && !clientSignatureDataUrl.isBlank()) {
            order.setClientSignatureUrl(clientSignatureDataUrl);
        }
        order.setStatus(status);
        RepairOrder saved = repairOrderRepository.save(order);
        log.info("[OR] Statut {} → {} garage={}", saved.getOrderNumber(), status, garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.forRepairOrderStatus(status), AuditAction.ENTITY_REPAIR_ORDER,
                saved.getId().toString(),
                String.format("OR %s : %s → %s (%s € TTC) — garage=%s",
                        saved.getOrderNumber(), current, status, saved.getTotalAmount(), garageId));
        return saved;
    }

    @Transactional
    public RepairOrder updateAwaitedPart(UUID id, UUID garageId, com.monpetitatelier.dto.request.AwaitedPartRequest request) {
        RepairOrder order = getRepairOrderById(id, garageId);
        order.setAwaitedPart(blankToNull(request.getAwaitedPart()));
        order.setPartSupplier(blankToNull(request.getPartSupplier()));
        order.setPartExpectedDate(request.getPartExpectedDate());
        return repairOrderRepository.save(order);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /**
     * Ajoute à l'OR les lignes d'un devis complémentaire que le client a accepté. Avant, ces
     * travaux étaient faits mais la facture tirée de l'OR ne les contenait pas.
     *
     * <p>Sans effet pour un devis qui n'est pas complémentaire (fait à partir des lignes de l'OR),
     * déjà ajouté, ou dont l'OR est facturé ou annulé : « À traiter » le signale alors.
     *
     * @return true si les lignes ont été ajoutées
     */
    @Transactional
    public boolean addAcceptedQuoteLines(Quote quote) {
        RepairOrder order = quote.getRepairOrder();
        if (order == null || !quote.isComplementary() || quote.getStatus() != QuoteStatus.ACCEPTED
                || quote.getLinesAddedToOrderAt() != null) {
            return false;
        }
        if (order.getStatus() == RepairOrderStatus.INVOICED || order.getStatus() == RepairOrderStatus.CANCELLED) {
            return false;
        }
        for (QuoteLine quoteLine : quote.getLines()) {
            order.getLines().add(toOrderLine(quoteLine, order));
        }
        calculateTotals(order);
        repairOrderRepository.save(order);
        quote.setLinesAddedToOrderAt(LocalDateTime.now());
        log.info("[OR] Lignes du devis {} ajoutées à l'OR {}", quote.getQuoteNumber(), order.getOrderNumber());
        auditLogService.logCurrentUser(order.getGarage().getId(), AuditAction.REPAIR_ORDER_QUOTE_ADDED,
                AuditAction.ENTITY_REPAIR_ORDER, order.getId().toString(),
                String.format("Devis accepté %s ajouté à l'OR %s (%s € TTC) — garage=%s",
                        quote.getQuoteNumber(), order.getOrderNumber(), quote.getTotalTtc(),
                        order.getGarage().getId()));
        return true;
    }

    /** Ligne d'OR reprise d'une ligne de devis, montants recalculés depuis le prix et la quantité. */
    public static RepairOrderLine toOrderLine(QuoteLine quoteLine, RepairOrder order) {
        BigDecimal unitPriceHt = quoteLine.getUnitPriceHt() != null ? quoteLine.getUnitPriceHt() : BigDecimal.ZERO;
        BigDecimal tvaRate = quoteLine.getTvaRate() != null ? quoteLine.getTvaRate() : BigDecimal.ZERO;
        BigDecimal qty = quoteLine.getQuantity() != null ? quoteLine.getQuantity() : BigDecimal.ONE;
        BigDecimal lineHt = unitPriceHt.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        BigDecimal lineTtc = lineHt.add(lineHt.multiply(tvaRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
        return RepairOrderLine.builder()
                .description(quoteLine.getDescription())
                .quantity(qty)
                .unitPrice(unitPriceHt)
                .tvaRate(tvaRate)
                .totalHt(lineHt)
                .totalTtc(lineTtc)
                .totalPrice(lineTtc)
                .lineType(quoteLine.getLineType() != null ? quoteLine.getLineType() : "OTHER")
                .repairOrder(order)
                .build();
    }

    @Transactional
    public RepairOrder recalculateAndSave(RepairOrder order) {
        calculateTotals(order);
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

        // Also compute labor from hours and rate only if no explicit LABOR lines exist
        boolean hasLaborLines = order.getLines() != null &&
            order.getLines().stream().anyMatch(l -> "LABOR".equalsIgnoreCase(l.getLineType()));
        if (!hasLaborLines && order.getLaborHours() != null && order.getHourlyRate() != null) {
            totalLabor = totalLabor.add(order.getLaborHours().multiply(order.getHourlyRate()));
        }

        order.setTotalParts(totalParts);
        order.setTotalLabor(totalLabor);
        order.setTotalAmount(totalParts.add(totalLabor));
    }

    private String generateOrderNumber(UUID garageId) {
        String dateKey = LocalDate.now().format(DATE_FORMAT);
        Number result = (Number) entityManager.createNativeQuery(
                "INSERT INTO repair_order_sequences (garage_id, date_key, next_val) " +
                "VALUES (?1, ?2, 1) " +
                "ON CONFLICT (garage_id, date_key) DO UPDATE " +
                "SET next_val = repair_order_sequences.next_val + 1 " +
                "RETURNING next_val")
                .setParameter(1, garageId)
                .setParameter(2, dateKey)
                .getSingleResult();
        return String.format("OR-%s-%04d", dateKey, result.intValue());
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
