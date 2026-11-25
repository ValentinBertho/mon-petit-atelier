package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AdHocMessageRequest;
import com.monpetitatelier.dto.request.RepairOrderRequest;
import com.monpetitatelier.dto.request.StatusUpdateRequest;
import com.monpetitatelier.dto.response.RepairOrderLineResponse;
import com.monpetitatelier.dto.response.RepairOrderResponse;
import com.monpetitatelier.entity.*;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.security.RequiresModule;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.service.AppointmentService;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.GarageManagementService;
import com.monpetitatelier.service.PdfGeneratorService;
import com.monpetitatelier.service.RepairOrderService;
import com.monpetitatelier.service.VehicleService;
import com.monpetitatelier.service.NotificationTriggerService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/repair-orders")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
@RequiresModule(GarageModule.COMMERCIAL)
public class RepairOrderController {

    private final RepairOrderService repairOrderService;
    private final PdfGeneratorService pdfGeneratorService;
    private final ClientService clientService;
    private final VehicleService vehicleService;
    private final AppointmentService appointmentService;
    private final QuoteRepository quoteRepository;
    private final GarageManagementService garageManagementService;
    private final InvoiceRepository invoiceRepository;
    private final NotificationTriggerService notificationTriggerService;
    private final EmailService emailService;

    @GetMapping
    public ResponseEntity<Page<RepairOrderResponse>> listRepairOrders(@PathVariable UUID garageId,
                                                                      @RequestParam(defaultValue = "0") int page,
                                                                      @RequestParam(defaultValue = "20") int size) {
        Page<RepairOrder> orders = repairOrderService.getRepairOrders(garageId, PageRequest.of(page, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt")));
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
                .mileageAtEntry(request.getMileageAtEntry())
                .nextMotDate(request.getNextMotDate())
                .nextServiceDate(request.getNextServiceDate())
                .status(RepairOrderStatus.DRAFT)
                .build();

        if (request.getClientId() != null) {
            order.setClient(clientService.getClientById(request.getClientId(), garageId));
        }
        if (request.getVehicleId() != null) {
            order.setVehicle(vehicleService.getVehicleById(request.getVehicleId(), garageId));
        }
        // Accueil rapide : l'OR ouvert pour le RDV du jour lui est rattaché (vue journée, fiche RDV).
        if (request.getAppointmentId() != null) {
            order.setAppointment(appointmentService.getAppointmentById(request.getAppointmentId(), garageId));
        }

        if (request.getLines() != null) {
            List<RepairOrderLine> lines = request.getLines().stream()
                    .map(lineReq -> {
                        BigDecimal resolvedTvaRate = lineReq.getTvaRate() != null
                                ? lineReq.getTvaRate()
                                : garageManagementService.getGarageById(garageId).getDefaultTvaRate();
                        BigDecimal totalHt = com.monpetitatelier.util.MoneyMath.lineHt(lineReq.getUnitPrice(), lineReq.getQuantity());
                        BigDecimal totalTtc = com.monpetitatelier.util.MoneyMath.lineTtc(totalHt, resolvedTvaRate);

                        return RepairOrderLine.builder()
                                .description(lineReq.getDescription())
                                .quantity(lineReq.getQuantity())
                                .unitPrice(lineReq.getUnitPrice())
                                .tvaRate(resolvedTvaRate)
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .totalPrice(totalTtc)
                                .lineType(lineReq.getLineType() != null ? lineReq.getLineType() : "PART")
                                .repairOrder(order)
                                .build();
                    })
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
                .mileageAtEntry(request.getMileageAtEntry())
                .nextMotDate(request.getNextMotDate())
                .nextServiceDate(request.getNextServiceDate())
                .build();

        if (request.getLines() != null) {
            List<RepairOrderLine> lines = request.getLines().stream()
                    .map(lineReq -> {
                        BigDecimal resolvedTvaRate = lineReq.getTvaRate() != null
                                ? lineReq.getTvaRate()
                                : garageManagementService.getGarageById(garageId).getDefaultTvaRate();
                        BigDecimal totalHt = com.monpetitatelier.util.MoneyMath.lineHt(lineReq.getUnitPrice(), lineReq.getQuantity());
                        BigDecimal totalTtc = com.monpetitatelier.util.MoneyMath.lineTtc(totalHt, resolvedTvaRate);

                        return RepairOrderLine.builder()
                                .description(lineReq.getDescription())
                                .quantity(lineReq.getQuantity())
                                .unitPrice(lineReq.getUnitPrice())
                                .tvaRate(resolvedTvaRate)
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .totalPrice(totalTtc)
                                .lineType(lineReq.getLineType() != null ? lineReq.getLineType() : "PART")
                                .build();
                    })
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
                                                            @RequestParam RepairOrderStatus status,
                                                            @RequestBody(required = false) StatusUpdateRequest request) {
        RepairOrder order = repairOrderService.updateStatus(id, garageId, status, request != null ? request.getClientSignatureDataUrl() : null);
        notificationTriggerService.notifyRepairOrderStatusChanged(order, status);
        return ResponseEntity.ok(mapToResponse(order));
    }

    /** Quelle pièce est attendue, chez qui, pour quand. Ouvert au mécanicien, comme le statut. */
    @PatchMapping("/{id}/awaited-part")
    public ResponseEntity<RepairOrderResponse> updateAwaitedPart(@PathVariable UUID garageId,
                                                                 @PathVariable UUID id,
                                                                 @Valid @RequestBody com.monpetitatelier.dto.request.AwaitedPartRequest request) {
        return ResponseEntity.ok(mapToResponse(repairOrderService.updateAwaitedPart(id, garageId, request)));
    }

    @PostMapping("/{id}/duplicate")
    @Transactional
    public ResponseEntity<RepairOrderResponse> duplicateRepairOrder(@PathVariable UUID garageId,
                                                                     @PathVariable UUID id) {
        RepairOrder duplicated = repairOrderService.duplicateRepairOrder(id, garageId);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(duplicated));
    }

    @PostMapping("/from-appointment/{appointmentId}")
    @Transactional
    public ResponseEntity<RepairOrderResponse> createFromAppointment(@PathVariable UUID garageId,
                                                                      @PathVariable UUID appointmentId) {
        Appointment appointment = appointmentService.getAppointmentById(appointmentId, garageId);

        RepairOrder order = RepairOrder.builder()
                .description(appointment.getService() != null ? appointment.getService().getName() : "")
                .notes(appointment.getNotes())
                .garage(appointment.getGarage())
                .client(appointment.getClient())
                .vehicle(appointment.getVehicle())
                .mechanic(appointment.getMechanic())
                .appointment(appointment)
                .build();

        RepairOrder saved = repairOrderService.createRepairOrder(garageId, order);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteRepairOrder(@PathVariable UUID garageId,
                                            @PathVariable UUID id) {
        repairOrderService.deleteRepairOrder(id, garageId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/from-quote/{quoteId}")
    @Transactional
    public ResponseEntity<RepairOrderResponse> createFromQuote(@PathVariable UUID garageId,
                                                                @PathVariable UUID quoteId) {
        Quote quote = quoteRepository.findByIdAndGarageId(quoteId, garageId)
                .orElseThrow(() -> new com.monpetitatelier.exception.ResourceNotFoundException("Quote", "id", quoteId));

        if (quote.getVehicle() == null) {
            throw new com.monpetitatelier.exception.BadRequestException(
                    "Le devis " + quote.getQuoteNumber() + " n'a pas de véhicule associé. Veuillez associer un véhicule au devis avant de créer un ordre de réparation.");
        }

        RepairOrder order = RepairOrder.builder()
                .description("Basé sur le devis " + quote.getQuoteNumber())
                .notes(quote.getNotes())
                .garage(quote.getGarage())
                .client(quote.getClient())
                .vehicle(quote.getVehicle())
                .appointment(quote.getAppointment())
                .status(RepairOrderStatus.DRAFT)
                .build();

        RepairOrder saved = repairOrderService.createRepairOrder(garageId, order);

// Link the quote
        quote.setRepairOrder(saved);

// Copy quote lines
        if (quote.getLines() != null && !quote.getLines().isEmpty()) {

            saved.getLines().clear();

            for (QuoteLine quoteLine : quote.getLines()) {
                BigDecimal unitPriceHt = quoteLine.getUnitPriceHt() != null ? quoteLine.getUnitPriceHt() : BigDecimal.ZERO;
                BigDecimal tvaRate = quoteLine.getTvaRate() != null ? quoteLine.getTvaRate() : BigDecimal.ZERO;
                BigDecimal qty = BigDecimal.valueOf(quoteLine.getQuantity() != null ? quoteLine.getQuantity() : 1);
                BigDecimal lineHt = unitPriceHt.multiply(qty).setScale(2, RoundingMode.HALF_UP);
                BigDecimal lineTtc = lineHt.add(lineHt.multiply(tvaRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
                RepairOrderLine line = RepairOrderLine.builder()
                        .description(quoteLine.getDescription())
                        .quantity(quoteLine.getQuantity())
                        .unitPrice(unitPriceHt)
                        .tvaRate(tvaRate)
                        .totalHt(lineHt)
                        .totalTtc(lineTtc)
                        .totalPrice(lineTtc)
                        .lineType(quoteLine.getLineType() != null ? quoteLine.getLineType() : "OTHER")
                        .repairOrder(saved)
                        .build();

                saved.getLines().add(line);
            }
        }

        // Recalcule totalParts + totalLabor + totalAmount maintenant que les lignes sont copiées
        repairOrderService.recalculateAndSave(saved);
        quoteRepository.save(quote);


        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PostMapping("/{id}/message")
    @Transactional
    public ResponseEntity<Void> sendAdHocMessage(@PathVariable UUID garageId,
                                                  @PathVariable UUID id,
                                                  @Valid @RequestBody AdHocMessageRequest request) {
        RepairOrder order = repairOrderService.getRepairOrderById(id, garageId);
        if (order.getClient() == null || order.getClient().getEmail() == null) {
            return ResponseEntity.badRequest().build();
        }
        emailService.sendAdHocMessageToClient(
                order.getClient().getEmail(),
                order.getClient().getFirstName(),
                order.getGarage().getName(),
                order.getOrderNumber(),
                request.getMessage(),
                order.getVehicle() != null && order.getVehicle().isCycle()
        );
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable UUID garageId,
                                              @PathVariable UUID id) {
        RepairOrder order = repairOrderService.getRepairOrderById(id, garageId);
        byte[] pdfBytes = pdfGeneratorService.generateRepairOrderPdf(order);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "OR-" + order.getOrderNumber() + ".pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
    }

    private RepairOrderResponse mapToResponse(RepairOrder order) {
        List<RepairOrderLineResponse> lineResponses = order.getLines() != null
                ? order.getLines().stream()
                        .map(this::mapToLineResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        // Look up linked documents
        Optional<Quote> linkedQuote = quoteRepository.findByRepairOrderId(order.getId());
        Optional<Invoice> linkedInvoice = invoiceRepository.findByRepairOrderId(order.getId());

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
                .clientSignatureUrl(order.getClientSignatureUrl())
                .mileageAtEntry(order.getMileageAtEntry())
                .mileageAtExit(order.getMileageAtExit())
                .awaitedPart(order.getAwaitedPart())
                .partSupplier(order.getPartSupplier())
                .partExpectedDate(order.getPartExpectedDate())
                .nextMotDate(order.getNextMotDate())
                .nextServiceDate(order.getNextServiceDate())
                .clientId(order.getClient() != null ? order.getClient().getId() : null)
                .clientFullName(order.getClient() != null
                        ? order.getClient().getFirstName() + " " + order.getClient().getLastName()
                        : null)
                .vehicleId(order.getVehicle() != null ? order.getVehicle().getId() : null)
                .vehicleInfo(order.getVehicle() != null
                        ? order.getVehicle().getDisplayLabel()
                        : null)
                .vehicleType(order.getVehicle() != null && order.getVehicle().getVehicleType() != null
                        ? order.getVehicle().getVehicleType().name() : null)
                .bikeType(order.getVehicle() != null && order.getVehicle().getBikeType() != null
                        ? order.getVehicle().getBikeType().name() : null)
                .mechanicId(order.getMechanic() != null ? order.getMechanic().getId() : null)
                .mechanicFullName(order.getMechanic() != null
                        ? order.getMechanic().getFirstName() + " " + order.getMechanic().getLastName()
                        : null)
                .appointmentId(order.getAppointment() != null ? order.getAppointment().getId() : null)
                .linkedQuoteNumber(linkedQuote.map(Quote::getQuoteNumber).orElse(null))
                .linkedQuoteId(linkedQuote.map(Quote::getId).orElse(null))
                .linkedQuoteStatus(linkedQuote.map(q -> q.getStatus().name()).orElse(null))
                .linkedInvoiceNumber(linkedInvoice.map(Invoice::getInvoiceNumber).orElse(null))
                .linkedInvoiceId(linkedInvoice.map(Invoice::getId).orElse(null))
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
                .tvaRate(line.getTvaRate())
                .totalHt(line.getTotalHt())
                .totalTtc(line.getTotalTtc())
                .totalPrice(line.getTotalPrice())
                .lineType(line.getLineType())
                .build();
    }
}
