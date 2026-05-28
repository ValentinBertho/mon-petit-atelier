package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.VehicleReceptionRequest;
import com.monpetitatelier.dto.response.VehicleReceptionResponse;
import com.monpetitatelier.entity.Vehicle;
import com.monpetitatelier.entity.VehicleReception;
import com.monpetitatelier.service.PdfGeneratorService;
import com.monpetitatelier.service.VehicleReceptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/vehicle-receptions")
@RequiredArgsConstructor
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
public class VehicleReceptionController {

    private final VehicleReceptionService vehicleReceptionService;
    private final PdfGeneratorService pdfGeneratorService;

    @PostMapping
    public ResponseEntity<VehicleReceptionResponse> create(@PathVariable UUID garageId,
                                                            @Valid @RequestBody VehicleReceptionRequest request) {
        VehicleReceptionResponse response = vehicleReceptionService.create(garageId, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/vehicle/{vehicleId}")
    public ResponseEntity<List<VehicleReceptionResponse>> getByVehicle(@PathVariable UUID garageId,
                                                                        @PathVariable UUID vehicleId) {
        List<VehicleReceptionResponse> responses = vehicleReceptionService.getByVehicle(garageId, vehicleId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/repair-order/{repairOrderId}")
    public ResponseEntity<List<VehicleReceptionResponse>> getByRepairOrder(@PathVariable UUID garageId,
                                                                            @PathVariable UUID repairOrderId) {
        List<VehicleReceptionResponse> responses = vehicleReceptionService.getByRepairOrder(garageId, repairOrderId);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VehicleReceptionResponse> getById(@PathVariable UUID garageId,
                                                             @PathVariable UUID id) {
        VehicleReceptionResponse response = vehicleReceptionService.getById(garageId, id);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<VehicleReceptionResponse> update(@PathVariable UUID garageId,
                                                            @PathVariable UUID id,
                                                            @Valid @RequestBody VehicleReceptionRequest request) {
        VehicleReceptionResponse response = vehicleReceptionService.update(garageId, id, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID garageId, @PathVariable UUID id) {
        vehicleReceptionService.delete(garageId, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> downloadPdf(@PathVariable UUID garageId, @PathVariable UUID id) {
        VehicleReception reception = vehicleReceptionService.getEntityById(garageId, id);
        byte[] pdfBytes = pdfGeneratorService.generateVehicleReceptionPdf(reception);

        String typeLabel = reception.getType() != null && reception.getType().name().equals("EXIT") ? "SORTIE" : "ENTREE";
        Vehicle v = reception.getVehicle();
        String plate = v != null && v.getRegistrationNumber() != null
                ? v.getRegistrationNumber().replaceAll("[^A-Za-z0-9-]", "_")
                : "VEHICULE";
        LocalDate date = reception.getPerformedAt() != null
                ? reception.getPerformedAt().toLocalDate()
                : LocalDate.now();
        String filename = "PV_RECEPTION_" + typeLabel + "_" + plate + "_"
                + date.format(DateTimeFormatter.ofPattern("yyyyMMdd")) + ".pdf";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", filename);

        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
}
