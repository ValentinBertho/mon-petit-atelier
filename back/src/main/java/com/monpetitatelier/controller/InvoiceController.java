package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.InvoiceRequest;
import com.monpetitatelier.dto.response.InvoiceLineResponse;
import com.monpetitatelier.dto.response.InvoiceResponse;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoiceLine;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.InvoiceService;
import com.monpetitatelier.service.RepairOrderService;
import com.monpetitatelier.service.QuoteService;
import com.monpetitatelier.service.VehicleService;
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
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/invoices")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final ClientService clientService;
    private final VehicleService vehicleService;
    private final RepairOrderService repairOrderService;
    private final QuoteService quoteService;

    @GetMapping
    public ResponseEntity<Page<InvoiceResponse>> listInvoices(@PathVariable UUID garageId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        Page<Invoice> invoices = invoiceService.getInvoices(garageId, PageRequest.of(page, size));
        Page<InvoiceResponse> responses = invoices.map(this::mapToResponse);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvoiceResponse> getInvoice(@PathVariable UUID garageId,
                                                      @PathVariable UUID id) {
        Invoice invoice = invoiceService.getInvoiceById(id, garageId);
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<InvoiceResponse> createInvoice(@PathVariable UUID garageId,
                                                         @Valid @RequestBody InvoiceRequest request) {
        Invoice invoice = Invoice.builder()
                .dueDate(request.getDueDate())
                .notes(request.getNotes())
                .status(InvoiceStatus.DRAFT)
                .build();

        if (request.getClientId() != null) {
            invoice.setClient(clientService.getClientById(request.getClientId(), garageId));
        }
        if (request.getRepairOrderId() != null) {
            invoice.setRepairOrder(repairOrderService.getRepairOrderById(request.getRepairOrderId(), garageId));
        }
        if (request.getQuoteId() != null) {
            invoice.setQuote(quoteService.getQuoteById(request.getQuoteId(), garageId));
        }

        if (request.getLines() != null) {
            List<InvoiceLine> lines = request.getLines().stream()
                    .map(lineReq -> {
                        BigDecimal totalHt = lineReq.getUnitPriceHt()
                                .multiply(BigDecimal.valueOf(lineReq.getQuantity()));
                        BigDecimal tvaAmount = totalHt.multiply(lineReq.getTvaRate())
                                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                        BigDecimal totalTtc = totalHt.add(tvaAmount);

                        return InvoiceLine.builder()
                                .description(lineReq.getDescription())
                                .quantity(lineReq.getQuantity())
                                .unitPriceHt(lineReq.getUnitPriceHt())
                                .tvaRate(lineReq.getTvaRate())
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .invoice(invoice)
                                .build();
                    })
                    .collect(Collectors.toList());
            invoice.setLines(lines);

            // Calculate totals
            BigDecimal totalHt = lines.stream().map(InvoiceLine::getTotalHt).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalTtc = lines.stream().map(InvoiceLine::getTotalTtc).reduce(BigDecimal.ZERO, BigDecimal::add);
            invoice.setTotalHt(totalHt);
            invoice.setTotalTtc(totalTtc);
            invoice.setTotalTva(totalTtc.subtract(totalHt));
        }

        Invoice saved = invoiceService.createInvoice(garageId, invoice);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<InvoiceResponse> updateStatus(@PathVariable UUID garageId,
                                                        @PathVariable UUID id,
                                                        @RequestParam InvoiceStatus status) {
        Invoice invoice = invoiceService.updateInvoiceStatus(id, garageId, status);
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    @PostMapping("/{id}/send-email")
    @Transactional
    public ResponseEntity<InvoiceResponse> sendInvoiceByEmail(@PathVariable UUID garageId,
                                                               @PathVariable UUID id) {
        Invoice invoice = invoiceService.getInvoiceById(id, garageId);
        if (invoice.getStatus() == InvoiceStatus.DRAFT) {
            invoice = invoiceService.updateInvoiceStatus(id, garageId, InvoiceStatus.ISSUED);
        }
        // In a real app, send email with PDF here
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    private InvoiceResponse mapToResponse(Invoice invoice) {
        List<InvoiceLineResponse> lineResponses = invoice.getLines() != null
                ? invoice.getLines().stream()
                        .map(this::mapToLineResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        return InvoiceResponse.builder()
                .id(invoice.getId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .status(invoice.getStatus().name())
                .issueDate(invoice.getIssueDate())
                .dueDate(invoice.getDueDate())
                .totalHt(invoice.getTotalHt())
                .totalTva(invoice.getTotalTva())
                .totalTtc(invoice.getTotalTtc())
                .notes(invoice.getNotes())
                .clientFullName(invoice.getClient() != null
                        ? invoice.getClient().getFirstName() + " " + invoice.getClient().getLastName()
                        : null)
                .vehicleInfo(invoice.getRepairOrder() != null && invoice.getRepairOrder().getVehicle() != null
                        ? invoice.getRepairOrder().getVehicle().getBrand() + " " + invoice.getRepairOrder().getVehicle().getModel()
                                + " - " + invoice.getRepairOrder().getVehicle().getRegistrationNumber()
                        : null)
                .repairOrderNumber(invoice.getRepairOrder() != null ? invoice.getRepairOrder().getOrderNumber() : null)
                .quoteNumber(invoice.getQuote() != null ? invoice.getQuote().getQuoteNumber() : null)
                .lines(lineResponses)
                .createdAt(invoice.getCreatedAt())
                .build();
    }

    private InvoiceLineResponse mapToLineResponse(InvoiceLine line) {
        return InvoiceLineResponse.builder()
                .id(line.getId())
                .description(line.getDescription())
                .quantity(line.getQuantity())
                .unitPriceHt(line.getUnitPriceHt())
                .tvaRate(line.getTvaRate())
                .totalHt(line.getTotalHt())
                .totalTtc(line.getTotalTtc())
                .build();
    }
}
