package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.InspectionReportItemRequest;
import com.monpetitatelier.dto.request.InspectionReportRequest;
import com.monpetitatelier.dto.response.InspectionReportItemResponse;
import com.monpetitatelier.dto.response.InspectionReportResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.InspectionReportRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InspectionReportService {

    private final InspectionReportRepository inspectionReportRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final QuoteService quoteService;
    private final EmailService emailService;

    @Transactional
    public InspectionReportResponse createOrUpdate(UUID garageId, UUID repairOrderId, InspectionReportRequest request) {
        RepairOrder order = repairOrderRepository.findByIdAndGarageId(repairOrderId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", repairOrderId));

        InspectionReport report = inspectionReportRepository.findByRepairOrderId(repairOrderId)
                .orElse(InspectionReport.builder().repairOrder(order).build());

        report.setNotes(request.getNotes());
        report.getItems().clear();

        if (request.getItems() != null) {
            int order2 = 0;
            for (InspectionReportItemRequest itemReq : request.getItems()) {
                InspectionReportItem item = InspectionReportItem.builder()
                        .report(report)
                        .category(itemReq.getCategory())
                        .label(itemReq.getLabel())
                        .status(itemReq.getStatus())
                        .notes(itemReq.getNotes())
                        .photoUrl(itemReq.getPhotoUrl())
                        .includeInQuote(itemReq.isIncludeInQuote())
                        .sortOrder(itemReq.getSortOrder() > 0 ? itemReq.getSortOrder() : order2)
                        .build();
                report.getItems().add(item);
                order2++;
            }
        }

        InspectionReport saved = inspectionReportRepository.save(report);
        return toResponse(saved);
    }

    public InspectionReportResponse getByRepairOrder(UUID garageId, UUID repairOrderId) {
        repairOrderRepository.findByIdAndGarageId(repairOrderId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", repairOrderId));
        return inspectionReportRepository.findByRepairOrderId(repairOrderId)
                .map(this::toResponse)
                .orElse(null);
    }

    @Transactional
    public InspectionReportResponse sendToClient(UUID garageId, UUID reportId) {
        InspectionReport report = inspectionReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("InspectionReport", "id", reportId));

        if (!report.getRepairOrder().getGarage().getId().equals(garageId)) {
            throw new ResourceNotFoundException("InspectionReport", "id", reportId);
        }

        RepairOrder ro = report.getRepairOrder();
        if (ro.getClient() == null || ro.getClient().getEmail() == null) {
            throw new BadRequestException("Le client n'a pas d'adresse email");
        }

        List<InspectionReportItemResponse> itemResponses = report.getItems().stream()
                .sorted((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()))
                .map(this::toItemResponse)
                .collect(Collectors.toList());

        String vehicleInfo = ro.getVehicle() != null
                ? ro.getVehicle().getBrand() + " " + ro.getVehicle().getModel() + " - " + ro.getVehicle().getRegistrationNumber()
                : "Véhicule inconnu";

        emailService.sendInspectionReportEmail(
                ro.getClient().getEmail(),
                ro.getClient().getFirstName(),
                ro.getGarage().getName(),
                ro.getOrderNumber(),
                vehicleInfo,
                itemResponses
        );

        report.setSentAt(LocalDateTime.now());
        InspectionReport saved = inspectionReportRepository.save(report);
        return toResponse(saved);
    }

    @Transactional
    public InspectionReportResponse generateQuoteFromReport(UUID garageId, UUID reportId) {
        InspectionReport report = inspectionReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("InspectionReport", "id", reportId));

        if (!report.getRepairOrder().getGarage().getId().equals(garageId)) {
            throw new ResourceNotFoundException("InspectionReport", "id", reportId);
        }

        RepairOrder ro = report.getRepairOrder();

        List<InspectionReportItem> itemsForQuote = report.getItems().stream()
                .filter(item -> item.isIncludeInQuote() ||
                        item.getStatus() == InspectionItemStatus.ORANGE ||
                        item.getStatus() == InspectionItemStatus.RED)
                .collect(Collectors.toList());

        if (itemsForQuote.isEmpty()) {
            throw new BadRequestException("Aucun point orange ou rouge à convertir en devis");
        }

        Quote quote = Quote.builder()
                .garage(ro.getGarage())
                .client(ro.getClient())
                .vehicle(ro.getVehicle())
                .repairOrder(ro)
                .appointment(ro.getAppointment())
                .status(QuoteStatus.DRAFT)
                .notes("Devis généré depuis le rapport d'inspection OR " + ro.getOrderNumber())
                .build();

        for (InspectionReportItem item : itemsForQuote) {
            String label = switch (item.getStatus()) {
                case ORANGE -> "⚠️ ";
                case RED    -> "🔴 ";
                default     -> "";
            } + item.getLabel();
            String description = item.getNotes() != null && !item.getNotes().isBlank()
                    ? label + " - " + item.getNotes()
                    : label;

            BigDecimal zero = BigDecimal.ZERO;
            QuoteLine line = QuoteLine.builder()
                    .quote(quote)
                    .description(description)
                    .quantity(1)
                    .unitPriceHt(zero)
                    .tvaRate(ro.getGarage().getDefaultTvaRate() != null ? ro.getGarage().getDefaultTvaRate() : new BigDecimal("20"))
                    .totalHt(zero)
                    .totalTtc(zero)
                    .lineType("OTHER")
                    .build();
            quote.getLines().add(line);
        }

        quote.setTotalHt(BigDecimal.ZERO);
        quote.setTotalTva(BigDecimal.ZERO);
        quote.setTotalTtc(BigDecimal.ZERO);

        quoteService.createQuote(garageId, quote);
        return toResponse(report);
    }

    private InspectionReportResponse toResponse(InspectionReport report) {
        RepairOrder ro = report.getRepairOrder();
        List<InspectionReportItemResponse> itemResponses = report.getItems() != null
                ? report.getItems().stream()
                        .sorted((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()))
                        .map(this::toItemResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        String vehicleInfo = ro.getVehicle() != null
                ? ro.getVehicle().getBrand() + " " + ro.getVehicle().getModel() + " - " + ro.getVehicle().getRegistrationNumber()
                : null;

        return InspectionReportResponse.builder()
                .id(report.getId())
                .repairOrderId(ro.getId())
                .repairOrderNumber(ro.getOrderNumber())
                .clientFullName(ro.getClient() != null
                        ? ro.getClient().getFirstName() + " " + ro.getClient().getLastName()
                        : null)
                .vehicleInfo(vehicleInfo)
                .notes(report.getNotes())
                .sentAt(report.getSentAt())
                .items(itemResponses)
                .createdAt(report.getCreatedAt())
                .build();
    }

    private InspectionReportItemResponse toItemResponse(InspectionReportItem item) {
        return InspectionReportItemResponse.builder()
                .id(item.getId())
                .category(item.getCategory().name())
                .label(item.getLabel())
                .status(item.getStatus().name())
                .notes(item.getNotes())
                .photoUrl(item.getPhotoUrl())
                .includeInQuote(item.isIncludeInQuote())
                .sortOrder(item.getSortOrder())
                .createdAt(item.getCreatedAt())
                .build();
    }
}
