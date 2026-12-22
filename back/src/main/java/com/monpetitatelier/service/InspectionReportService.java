package com.monpetitatelier.service;

import com.monpetitatelier.dto.request.InspectionReportItemRequest;
import com.monpetitatelier.dto.request.InspectionReportRequest;
import com.monpetitatelier.dto.response.InspectionReportItemResponse;
import com.monpetitatelier.dto.response.InspectionReportItemResponse.CatalogItemRef;
import com.monpetitatelier.dto.response.InspectionReportResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.entity.GarageService;
import com.monpetitatelier.repository.InspectionReportRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.repository.GarageServiceRepository;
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
    private final GarageServiceRepository catalogItemRepository;
    private final QuoteService quoteService;
    private final EmailService emailService;
    private final PdfGeneratorService pdfGeneratorService;

    @Transactional
    public InspectionReportResponse createOrUpdate(UUID garageId, UUID repairOrderId, InspectionReportRequest request) {
        RepairOrder order = repairOrderRepository.findByIdAndGarageId(repairOrderId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("RepairOrder", "id", repairOrderId));

        InspectionReport report = inspectionReportRepository.findByRepairOrderId(repairOrderId)
                .orElse(InspectionReport.builder().repairOrder(order).build());

        report.setNotes(request.getNotes());
        report.getItems().clear();

        if (request.getItems() != null) {
            int idx = 0;
            for (InspectionReportItemRequest itemReq : request.getItems()) {
                List<UUID> ids = itemReq.getCatalogItemIds() != null ? itemReq.getCatalogItemIds() : Collections.emptyList();
                InspectionReportItem item = InspectionReportItem.builder()
                        .report(report)
                        .category(itemReq.getCategory())
                        .label(itemReq.getLabel())
                        .status(itemReq.getStatus())
                        .notes(itemReq.getNotes())
                        .photoUrl(itemReq.getPhotoUrl())
                        .includeInQuote(itemReq.isIncludeInQuote())
                        .sortOrder(itemReq.getSortOrder() > 0 ? itemReq.getSortOrder() : idx)
                        .catalogItemIds(ids)
                        .build();
                report.getItems().add(item);
                idx++;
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
        // Un point non vérifié serait lu « bon état » par le client : le rapport doit être complet.
        long unchecked = report.getItems().stream()
                .filter(item -> item.getStatus() == InspectionItemStatus.UNCHECKED).count();
        if (unchecked > 0) {
            throw new BadRequestException(unchecked == 1
                    ? "1 point n'est pas encore vérifié"
                    : unchecked + " points ne sont pas encore vérifiés");
        }

        String vehicleInfo = ro.getVehicle() != null
                ? ro.getVehicle().getDisplayLabel()
                : "Véhicule inconnu";

        // Generate PDF
        byte[] pdfBytes = pdfGeneratorService.generateInspectionReportPdf(report);

        emailService.sendInspectionReportEmail(
                ro.getClient().getEmail(),
                ro.getClient().getFirstName(),
                ro.getGarage().getName(),
                ro.getOrderNumber(),
                vehicleInfo,
                pdfBytes,
                ro.getVehicle() != null && ro.getVehicle().isCycle()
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
                .filter(item -> item.isIncludeInQuote()
                        && (item.getStatus() == InspectionItemStatus.ORANGE
                        || item.getStatus() == InspectionItemStatus.RED))
                .collect(Collectors.toList());

        if (itemsForQuote.isEmpty()) {
            throw new BadRequestException("Aucun point à mettre au devis : cochez « Inclure dans le devis » sur un point orange ou rouge");
        }

        Quote quote = Quote.builder()
                .garage(ro.getGarage())
                .client(ro.getClient())
                .vehicle(ro.getVehicle())
                .repairOrder(ro)
                .complementary(true)
                .appointment(ro.getAppointment())
                .status(QuoteStatus.DRAFT)
                .build();

        BigDecimal defaultTva = ro.getGarage().getDefaultTvaRate() != null
                ? ro.getGarage().getDefaultTvaRate() : new BigDecimal("20");

        for (InspectionReportItem item : itemsForQuote) {
            String prefix = switch (item.getStatus()) {
                case ORANGE -> "⚠️ ";
                case RED    -> "🔴 ";
                default     -> "";
            };
            String baseDescription = prefix + item.getLabel();
            if (item.getNotes() != null && !item.getNotes().isBlank()) {
                baseDescription += " — " + item.getNotes();
            }

            if (!item.getCatalogItemIds().isEmpty()) {
                // One quote line per linked catalog item
                for (UUID catId : item.getCatalogItemIds()) {
                    // Seuls les articles du catalogue de cet atelier : un id d'un autre atelier n'apporte ni
                    // prix ni libellé au devis.
                    GarageService catalogItem = catalogItemRepository.findByIdAndGarageId(catId, garageId).orElse(null);
                    BigDecimal unitPrice = BigDecimal.ZERO;
                    BigDecimal tva = defaultTva;
                    String lineType = "OTHER";
                    String description = baseDescription;
                    if (catalogItem != null) {
                        unitPrice = catalogItem.getPriceHt() != null ? catalogItem.getPriceHt() : BigDecimal.ZERO;
                        tva = catalogItem.getTvaRate();
                        lineType = catalogItem.getLineType();
                        description = baseDescription + " [" + catalogItem.getName() + "]";
                    }
                    BigDecimal totalHt = unitPrice;
                    BigDecimal totalTtc = unitPrice.multiply(BigDecimal.ONE.add(tva.divide(new BigDecimal("100"))));
                    quote.getLines().add(QuoteLine.builder()
                            .quote(quote)
                            .description(description)
                            .quantity(java.math.BigDecimal.ONE)
                            .unitPriceHt(unitPrice)
                            .tvaRate(tva)
                            .totalHt(totalHt)
                            .totalTtc(totalTtc)
                            .lineType(lineType)
                            .build());
                }
            } else {
                // No linked item — create a line with zero price
                BigDecimal totalTtc = BigDecimal.ZERO.multiply(BigDecimal.ONE.add(defaultTva.divide(new BigDecimal("100"))));
                quote.getLines().add(QuoteLine.builder()
                        .quote(quote)
                        .description(baseDescription)
                        .quantity(java.math.BigDecimal.ONE)
                        .unitPriceHt(BigDecimal.ZERO)
                        .tvaRate(defaultTva)
                        .totalHt(BigDecimal.ZERO)
                        .totalTtc(totalTtc)
                        .lineType("OTHER")
                        .build());
            }
        }

        BigDecimal totalHt = quote.getLines().stream()
                .map(QuoteLine::getTotalHt).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalTtc = quote.getLines().stream()
                .map(QuoteLine::getTotalTtc).reduce(BigDecimal.ZERO, BigDecimal::add);

        quote.setTotalHt(totalHt);
        quote.setTotalTva(totalTtc.subtract(totalHt));
        quote.setTotalTtc(totalTtc);

        Quote savedQuote = quoteService.createQuote(garageId, quote);

        InspectionReportResponse response = toResponse(report);
        response.setCreatedQuoteId(savedQuote.getId());
        return response;
    }

    @Transactional(readOnly = true)
    public byte[] generatePdf(UUID garageId, UUID reportId) {
        InspectionReport report = inspectionReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("InspectionReport", "id", reportId));
        if (!report.getRepairOrder().getGarage().getId().equals(garageId)) {
            throw new ResourceNotFoundException("InspectionReport", "id", reportId);
        }
        return pdfGeneratorService.generateInspectionReportPdf(report);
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
                ? ro.getVehicle().getDisplayLabel()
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
        UUID garageId = item.getReport().getRepairOrder().getGarage().getId();
        List<CatalogItemRef> catalogItems = item.getCatalogItemIds().stream()
                .map(id -> {
                    GarageService cat = catalogItemRepository.findByIdAndGarageId(id, garageId).orElse(null);
                    return CatalogItemRef.builder()
                            .id(id)
                            .name(cat != null ? cat.getName() : "Article supprimé")
                            .build();
                })
                .collect(Collectors.toList());

        return InspectionReportItemResponse.builder()
                .id(item.getId())
                .category(item.getCategory().name())
                .label(item.getLabel())
                .status(item.getStatus().name())
                .notes(item.getNotes())
                .photoUrl(item.getPhotoUrl())
                .includeInQuote(item.isIncludeInQuote())
                .sortOrder(item.getSortOrder())
                .catalogItems(catalogItems)
                .createdAt(item.getCreatedAt())
                .build();
    }
}
