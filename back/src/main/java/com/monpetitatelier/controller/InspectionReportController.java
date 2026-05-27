package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.InspectionReportRequest;
import com.monpetitatelier.dto.response.InspectionReportResponse;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.security.RequiresModule;
import com.monpetitatelier.service.InspectionReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/repair-orders/{repairOrderId}/inspection")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
@RequiresModule(GarageModule.COMMERCIAL)
public class InspectionReportController {

    private final InspectionReportService inspectionReportService;

    @GetMapping
    public ResponseEntity<InspectionReportResponse> getReport(@PathVariable UUID garageId,
                                                               @PathVariable UUID repairOrderId) {
        InspectionReportResponse report = inspectionReportService.getByRepairOrder(garageId, repairOrderId);
        if (report == null) return ResponseEntity.noContent().build();
        return ResponseEntity.ok(report);
    }

    @PutMapping
    @Transactional
    public ResponseEntity<InspectionReportResponse> createOrUpdate(@PathVariable UUID garageId,
                                                                     @PathVariable UUID repairOrderId,
                                                                     @Valid @RequestBody InspectionReportRequest request) {
        InspectionReportResponse report = inspectionReportService.createOrUpdate(garageId, repairOrderId, request);
        return ResponseEntity.ok(report);
    }

    @PostMapping("/{reportId}/send")
    @Transactional
    public ResponseEntity<InspectionReportResponse> sendToClient(@PathVariable UUID garageId,
                                                                   @PathVariable UUID repairOrderId,
                                                                   @PathVariable UUID reportId) {
        InspectionReportResponse report = inspectionReportService.sendToClient(garageId, reportId);
        return ResponseEntity.ok(report);
    }

    @PostMapping("/{reportId}/generate-quote")
    @Transactional
    public ResponseEntity<InspectionReportResponse> generateQuote(@PathVariable UUID garageId,
                                                                    @PathVariable UUID repairOrderId,
                                                                    @PathVariable UUID reportId) {
        InspectionReportResponse report = inspectionReportService.generateQuoteFromReport(garageId, reportId);
        return ResponseEntity.ok(report);
    }

    @GetMapping("/{reportId}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable UUID garageId,
                                               @PathVariable UUID repairOrderId,
                                               @PathVariable UUID reportId) {
        byte[] pdf = inspectionReportService.generatePdf(garageId, reportId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Rapport-inspection.pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
