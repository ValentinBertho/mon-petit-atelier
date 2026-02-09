package com.monpetitatelier.controller;

import com.monpetitatelier.dto.response.InvoiceResponse;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/garages/{garageId}/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @GetMapping
    public ResponseEntity<Page<InvoiceResponse>> listInvoices(@PathVariable UUID garageId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        Page<Invoice> invoices = invoiceService.getInvoicesByGarageId(garageId, PageRequest.of(page, size));
        Page<InvoiceResponse> responses = invoices.map(this::mapToResponse);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvoiceResponse> getInvoice(@PathVariable UUID garageId,
                                                      @PathVariable UUID id) {
        Invoice invoice = invoiceService.getInvoiceById(garageId, id);
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    @PostMapping
    public ResponseEntity<InvoiceResponse> createInvoice(@PathVariable UUID garageId,
                                                         @RequestBody Invoice invoiceData) {
        Invoice saved = invoiceService.createInvoice(garageId, invoiceData);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PutMapping("/{id}")
    public ResponseEntity<InvoiceResponse> updateInvoice(@PathVariable UUID garageId,
                                                         @PathVariable UUID id,
                                                         @RequestBody Invoice invoiceData) {
        Invoice updated = invoiceService.updateInvoice(garageId, id, invoiceData);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteInvoice(@PathVariable UUID garageId,
                                              @PathVariable UUID id) {
        invoiceService.deleteInvoice(garageId, id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<InvoiceResponse> updateStatus(@PathVariable UUID garageId,
                                                        @PathVariable UUID id,
                                                        @RequestParam InvoiceStatus status) {
        Invoice invoice = invoiceService.updateStatus(garageId, id, status);
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    private InvoiceResponse mapToResponse(Invoice invoice) {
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
                .createdAt(invoice.getCreatedAt())
                .build();
    }
}
