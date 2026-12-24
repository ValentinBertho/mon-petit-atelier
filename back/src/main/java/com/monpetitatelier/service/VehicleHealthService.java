package com.monpetitatelier.service;

import com.monpetitatelier.dto.response.VehicleHealthResponse;
import com.monpetitatelier.dto.response.VehicleHealthResponse.Finding;
import com.monpetitatelier.dto.response.VehicleHealthResponse.MileageReading;
import com.monpetitatelier.entity.InspectionReport;
import com.monpetitatelier.entity.InspectionReportItem;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.VehicleReception;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.InspectionReportItemRepository;
import com.monpetitatelier.repository.InspectionReportRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.VehicleReceptionRepository;
import com.monpetitatelier.repository.VehicleRepository;
import com.monpetitatelier.util.AuditAction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Set;

/**
 * Carnet de santé du véhicule.
 *
 * <p>Un point relevé ORANGE ou ROUGE reste ouvert tant qu'aucune inspection suivante ne l'a revu
 * et que l'atelier ne l'a pas marqué traité. Les points sont rapprochés d'une inspection à l'autre
 * par catégorie et libellé : c'est la liste du modèle d'inspection de l'atelier, donc stable.
 */
@Service
@RequiredArgsConstructor
public class VehicleHealthService {

    private final VehicleRepository vehicleRepository;
    private final InspectionReportRepository inspectionReportRepository;
    private final InspectionReportItemRepository inspectionReportItemRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final VehicleReceptionRepository vehicleReceptionRepository;
    private final AuditLogService auditLogService;

    @Transactional(readOnly = true)
    public VehicleHealthResponse getHealth(UUID garageId, UUID vehicleId) {
        vehicleRepository.findByIdAndGarageId(vehicleId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle", "id", vehicleId));

        List<MileageReading> mileage = mileageHistory(garageId, vehicleId);
        return new VehicleHealthResponse(
                openFindings(inspectionReportRepository.findForVehicleHealth(vehicleId, garageId)),
                mileage,
                estimateAnnualMileage(mileage));
    }

    @Transactional
    public void resolveFinding(UUID garageId, UUID vehicleId, UUID itemId, String note) {
        InspectionReportItem item = inspectionReportItemRepository.findForVehicle(itemId, garageId, vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException("InspectionReportItem", "id", itemId));
        if (item.getResolvedAt() != null) return;

        item.setResolvedAt(LocalDateTime.now());
        item.setResolutionNote(note == null || note.isBlank() ? null : note.strip());
        inspectionReportItemRepository.save(item);
        auditLogService.logCurrentUser(garageId, AuditAction.VEHICLE_HEALTH_FINDING_RESOLVED, AuditAction.ENTITY_VEHICLE,
                vehicleId.toString(), "Point « " + item.getLabel() + " » marqué traité — garage=" + garageId);
    }

    /**
     * Ce que le client voit dans son espace : seulement les points d'un rapport qui lui a été
     * envoyé, à lui et pas au propriétaire précédent, et seulement s'ils sont toujours ouverts pour
     * l'atelier (une inspection plus récente, même non envoyée, ou un clic « Traité » les retire).
     *
     * @param clientIds les fiches de la personne, une par atelier
     */
    @Transactional(readOnly = true)
    public List<Finding> getFindingsSharedWithClient(UUID garageId, UUID vehicleId, Set<UUID> clientIds) {
        List<InspectionReport> reports = inspectionReportRepository.findForVehicleHealth(vehicleId, garageId);
        return sharedWithClient(reports, clientIds);
    }

    static List<Finding> sharedWithClient(List<InspectionReport> reportsOldestFirst, Set<UUID> clientIds) {
        Set<String> stillOpen = openFindings(reportsOldestFirst).stream()
                .map(f -> key(f.category(), f.label())).collect(Collectors.toSet());
        List<InspectionReport> sent = reportsOldestFirst.stream()
                .filter(r -> r.getSentAt() != null && clientIds.contains(r.getRepairOrder().getClient().getId()))
                .toList();
        return openFindings(sent).stream()
                .filter(f -> stillOpen.contains(key(f.category(), f.label())))
                .toList();
    }

    private static String key(Object category, String label) {
        return category + "|" + label.strip().toLowerCase(Locale.ROOT);
    }

    /** Points encore à suivre d'après des inspections triées de la plus ancienne à la plus récente. */
    public static List<Finding> openFindings(List<InspectionReport> reportsOldestFirst) {
        Map<String, Finding> open = new LinkedHashMap<>();
        for (InspectionReport report : reportsOldestFirst) {
            LocalDate date = report.getCreatedAt().toLocalDate();
            for (InspectionReportItem item : report.getItems()) {
                String key = key(item.getCategory(), item.getLabel());
                Finding previous = open.remove(key);
                if (item.getStatus() == InspectionItemStatus.GREEN || item.getResolvedAt() != null) {
                    continue;
                }
                RepairOrder ro = report.getRepairOrder();
                open.put(key, new Finding(
                        item.getId(),
                        item.getCategory().name(),
                        item.getLabel(),
                        item.getStatus().name(),
                        item.getNotes(),
                        item.getPhotoUrl(),
                        previous != null ? previous.since() : date,
                        date,
                        ro.getId(),
                        ro.getOrderNumber()));
            }
        }
        List<Finding> result = new ArrayList<>(open.values());
        result.sort(Comparator.comparing((Finding f) -> "RED".equals(f.status()) ? 0 : 1)
                .thenComparing(Finding::since));
        return result;
    }

    private List<MileageReading> mileageHistory(UUID garageId, UUID vehicleId) {
        List<MileageReading> raw = new ArrayList<>();
        for (RepairOrder ro : repairOrderRepository.findByVehicleIdAndGarageIdOrderByCreatedAtDesc(vehicleId, garageId)) {
            if (ro.getMileageAtEntry() != null) {
                raw.add(new MileageReading(ro.getCreatedAt().toLocalDate(), ro.getMileageAtEntry(), "ENTRY",
                        ro.getId(), ro.getOrderNumber(), false));
            }
            if (ro.getMileageAtExit() != null) {
                // Pas de date de clôture stockée : la dernière modification de l'OR en tient lieu.
                raw.add(new MileageReading(ro.getUpdatedAt().toLocalDate(), ro.getMileageAtExit(), "EXIT",
                        ro.getId(), ro.getOrderNumber(), false));
            }
        }
        for (VehicleReception reception : vehicleReceptionRepository.findByGarageIdAndVehicleIdOrderByCreatedAtDesc(garageId, vehicleId)) {
            if (reception.getMileage() == null) continue;
            LocalDateTime when = reception.getPerformedAt() != null ? reception.getPerformedAt() : reception.getCreatedAt();
            UUID roId = reception.getRepairOrder() != null ? reception.getRepairOrder().getId() : null;
            raw.add(new MileageReading(when.toLocalDate(), reception.getMileage(), "RECEPTION", roId, null, false));
        }
        return withDecreasesFlagged(raw);
    }

    /** Trie par date puis kilométrage, retire les doublons exacts et signale les relevés en baisse. */
    static List<MileageReading> withDecreasesFlagged(List<MileageReading> raw) {
        List<MileageReading> sorted = new ArrayList<>(raw);
        sorted.sort(Comparator.comparing(MileageReading::date).thenComparingInt(MileageReading::mileage));

        List<MileageReading> result = new ArrayList<>();
        Integer highest = null;
        MileageReading last = null;
        for (MileageReading r : sorted) {
            if (last != null && last.date().equals(r.date()) && last.mileage() == r.mileage()) continue;
            boolean lower = highest != null && r.mileage() < highest;
            result.add(new MileageReading(r.date(), r.mileage(), r.source(), r.repairOrderId(), r.reference(), lower));
            highest = highest == null ? r.mileage() : Math.max(highest, r.mileage());
            last = r;
        }
        return result;
    }

    /** Kilométrage annuel moyen, si les relevés couvrent au moins trois mois. */
    static Integer estimateAnnualMileage(List<MileageReading> readings) {
        List<MileageReading> consistent = readings.stream().filter(r -> !r.lowerThanPrevious()).toList();
        if (consistent.size() < 2) return null;
        MileageReading first = consistent.get(0);
        MileageReading last = consistent.get(consistent.size() - 1);
        long days = ChronoUnit.DAYS.between(first.date(), last.date());
        if (days < 90 || last.mileage() <= first.mileage()) return null;
        return (int) Math.round((last.mileage() - first.mileage()) * 365.0 / days);
    }
}
