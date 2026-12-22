package com.monpetitatelier.controller;

import com.monpetitatelier.security.GarageAccessValidator;
import com.monpetitatelier.dto.request.DepositRequest;
import com.monpetitatelier.dto.request.InvoiceRequest;
import com.monpetitatelier.dto.request.InvoiceStatusUpdateRequest;
import com.monpetitatelier.dto.request.PaymentCancelRequest;
import com.monpetitatelier.dto.response.InvoiceLineResponse;
import com.monpetitatelier.dto.response.InvoiceResponse;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoiceLine;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.entity.enums.PaymentMethod;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.dto.request.AdHocMessageRequest;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.InvoiceService;
import com.monpetitatelier.service.PdfGeneratorService;
import com.monpetitatelier.service.RepairOrderService;
import com.monpetitatelier.service.QuoteService;
import com.monpetitatelier.service.VehicleService;
import com.monpetitatelier.service.NotificationTriggerService;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.security.RequiresModule;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.core.io.ByteArrayResource;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/invoices")
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
// Factures, avoirs et règlements : réservés au propriétaire. Le mécanicien n'y a pas accès,
// ni en lecture (montants, encaissements) ni en écriture.
@PreAuthorize(GarageAccessValidator.OWNER_OF_GARAGE)
@RequiresModule(GarageModule.COMMERCIAL)
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final InvoiceRepository invoiceRepository;
    private final PdfGeneratorService pdfGeneratorService;
    private final ClientService clientService;
    private final VehicleService vehicleService;
    private final RepairOrderService repairOrderService;
    private final QuoteService quoteService;
    private final QuoteRepository quoteRepository;
    private final NotificationTriggerService notificationTriggerService;
    private final EmailService emailService;
    private final com.monpetitatelier.service.AutomationSettingsService automationSettingsService;

    @GetMapping
    public ResponseEntity<Page<InvoiceResponse>> listInvoices(@PathVariable UUID garageId,
                                                              @RequestParam(defaultValue = "0") int page,
                                                              @RequestParam(defaultValue = "20") int size) {
        Page<Invoice> invoices = invoiceService.getInvoices(garageId, PageRequest.of(page, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt")));
        Page<InvoiceResponse> responses = invoices.map(this::mapToResponse);
        return ResponseEntity.ok(responses);
    }


    @GetMapping("/export")
    public ResponseEntity<ByteArrayResource> exportCsv(@PathVariable UUID garageId,
                                                        @RequestParam(required = false) String from,
                                                        @RequestParam(required = false) String to) {
        List<Invoice> invoices = invoiceService.getInvoices(garageId, PageRequest.of(0, 10000)).getContent();

        java.time.LocalDate fromDate = (from != null && !from.isBlank()) ? java.time.LocalDate.parse(from) : null;
        java.time.LocalDate toDate   = (to   != null && !to.isBlank())   ? java.time.LocalDate.parse(to)   : null;

        if (fromDate != null || toDate != null) {
            invoices = invoices.stream()
                    .filter(inv -> (fromDate == null || !inv.getIssueDate().isBefore(fromDate))
                                && (toDate   == null || !inv.getIssueDate().isAfter(toDate)))
                    .collect(Collectors.toList());
        }

        StringBuilder csv = new StringBuilder();
        csv.append("Numero;Type;Date;Echeance;Client;HT;TVA;TTC;Statut;ModePaiement;DatePaiement\n");
        for (Invoice invoice : invoices) {
            String docType = invoice.getType() == InvoiceType.CREDIT_NOTE ? "AVOIR" : "FACTURE";
            csv.append(invoice.getInvoiceNumber() != null ? invoice.getInvoiceNumber() : "BROUILLON").append(';')
                    .append(docType).append(';')
                    .append(invoice.getIssueDate()).append(';')
                    .append(invoice.getDueDate() != null ? invoice.getDueDate() : "").append(';')
                    .append(invoice.getClient() != null ? (invoice.getClient().getFirstName() + " " + invoice.getClient().getLastName()) : "").append(';')
                    .append(invoice.getTotalHt() != null ? invoice.getTotalHt() : BigDecimal.ZERO).append(';')
                    .append(invoice.getTotalTva() != null ? invoice.getTotalTva() : BigDecimal.ZERO).append(';')
                    .append(invoice.getTotalTtc() != null ? invoice.getTotalTtc() : BigDecimal.ZERO).append(';')
                    .append(invoice.getStatus().name()).append(';')
                    .append(invoice.getPaymentMethod() != null ? invoice.getPaymentMethod().name() : "").append(';')
                    .append(invoice.getPaymentDate() != null ? invoice.getPaymentDate() : "").append('\n');
        }

        byte[] bytes = csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String filename = "journal-ventes" + (fromDate != null ? "-" + fromDate : "") + (toDate != null ? "-au-" + toDate : "") + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .contentLength(bytes.length)
                .body(new ByteArrayResource(bytes));
    }

    @GetMapping("/{id}")
    public ResponseEntity<InvoiceResponse> getInvoice(@PathVariable UUID garageId,
                                                      @PathVariable UUID id) {
        Invoice invoice = invoiceService.getInvoiceById(id, garageId);
        Invoice creditNote = invoiceRepository.findByCreditNoteForInvoiceId(invoice.getId()).orElse(null);
        return ResponseEntity.ok(mapToResponseWithCreditNote(invoice, creditNote));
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
        if (request.getOperationCategory() != null) {
            invoice.setOperationCategory(request.getOperationCategory());
        }

        if (request.getClientId() != null) {
            invoice.setClient(clientService.getClientById(request.getClientId(), garageId));
        }
        if (request.getRepairOrderId() != null) {
            invoice.setRepairOrder(repairOrderService.getRepairOrderById(request.getRepairOrderId(), garageId));
        }
        if (request.getQuoteId() != null) {
            invoice.setQuote(quoteService.getQuoteById(request.getQuoteId(), garageId));
        }

        if (request.getAppointmentId() != null) {
            invoice.setAppointment(invoiceService.getBillableAppointment(
                    request.getAppointmentId(), garageId, request.getClientId()));
        }

        if (request.getLines() != null) {
            List<InvoiceLine> lines = request.getLines().stream()
                    .map(lineReq -> {
                        BigDecimal totalHt = com.monpetitatelier.util.MoneyMath.lineHt(
                                lineReq.getUnitPriceHt(), lineReq.getQuantity());
                        BigDecimal totalTtc = com.monpetitatelier.util.MoneyMath.lineTtc(totalHt, lineReq.getTvaRate());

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
                                                        @RequestParam InvoiceStatus status,
                                                        @RequestBody(required = false) InvoiceStatusUpdateRequest body) {
        Invoice invoice;
        if (status == InvoiceStatus.PAID) {
            // Solder via le service : le reste à payer est enregistré comme un règlement daté, sinon
            // la facture n'apparaîtrait ni au récap caisse ni au journal de banque de l'export FEC.
            // Pas de passage préalable par updateInvoiceStatus : la facture serait déjà PAID quand le
            // règlement est enregistré, et celui-ci serait refusé.
            invoice = invoiceService.settleInvoice(
                    id, garageId,
                    body != null && body.getPaymentMethod() != null ? body.getPaymentMethod().name() : null,
                    body != null ? body.getPaymentDate() : null);
        } else {
            invoice = invoiceService.updateInvoiceStatus(id, garageId, status);
        }
        if (status == InvoiceStatus.PAID) {
            try {
                notificationTriggerService.notifyInvoicePaid(invoice);
            } catch (Exception e) {
                log.warn("[FACTURE] Notification (facture payée) en échec: {}", e.getMessage());
            }
        }
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    @PatchMapping("/{id}/deposit")
    @Transactional
    public ResponseEntity<InvoiceResponse> applyDeposit(@PathVariable UUID garageId,
                                                        @PathVariable UUID id,
                                                        @RequestBody DepositRequest req) {
        Invoice invoice = invoiceService.applyDeposit(id, garageId, req.getDepositAmount(),
                req.getPaymentMethod(), req.getPaymentDate());
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            try {
                notificationTriggerService.notifyInvoicePaid(invoice);
            } catch (Exception e) {
                log.warn("[FACTURE] Notification (facture payée) en échec: {}", e.getMessage());
            }
        }
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    /** Annule un règlement saisi par erreur : l'original reste, une ligne inverse le compense. */
    @PostMapping("/{id}/payments/{paymentId}/cancel")
    @Transactional
    public ResponseEntity<InvoiceResponse> cancelPayment(@PathVariable UUID garageId,
                                                         @PathVariable UUID id,
                                                         @PathVariable UUID paymentId,
                                                         @Valid @RequestBody PaymentCancelRequest request) {
        return ResponseEntity.ok(mapToResponse(invoiceService.cancelPayment(id, paymentId, garageId, request.getReason())));
    }

    @PostMapping("/{id}/issue")
    @Transactional
    public ResponseEntity<InvoiceResponse> issueInvoice(@PathVariable UUID garageId,
                                                         @PathVariable UUID id,
                                                         @RequestParam(required = false) Boolean notify) {
        Invoice invoice = invoiceService.issueInvoice(id, garageId);
        // Sans précision, l'interrupteur « Envoyer la facture à l'émission » de l'atelier décide.
        // « Finaliser sans envoyer » passe notify=false.
        boolean sendEmail = notify != null ? notify
                : automationSettingsService.getForGarageOrDefault(garageId).isInvoiceAutoSendOnCreation();
        if (sendEmail) {
            notificationTriggerService.notifyInvoiceIssued(invoice);
        }
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    @PostMapping("/{id}/cancel")
    @Transactional
    public ResponseEntity<InvoiceResponse> cancelDraftInvoice(@PathVariable UUID garageId,
                                                               @PathVariable UUID id) {
        Invoice invoice = invoiceService.cancelDraftInvoice(id, garageId);
        return ResponseEntity.ok(mapToResponse(invoice));
    }

    @PostMapping("/{id}/send-email")
    @Transactional
    public ResponseEntity<InvoiceResponse> sendInvoiceByEmail(@PathVariable UUID garageId,
                                                               @PathVariable UUID id) {
        Invoice invoice = invoiceService.getInvoiceById(id, garageId);
        if (invoice.getStatus() == InvoiceStatus.DRAFT) {
            invoice = invoiceService.issueInvoice(id, garageId);
        }
        var delivery = notificationTriggerService.notifyInvoiceIssued(invoice);
        InvoiceResponse response = mapToResponse(invoice);
        response.setEmailDelivery(delivery);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/message")
    @Transactional
    public ResponseEntity<Void> sendAdHocMessage(@PathVariable UUID garageId,
                                                  @PathVariable UUID id,
                                                  @Valid @RequestBody AdHocMessageRequest request) {
        Invoice invoice = invoiceService.getInvoiceById(id, garageId);
        if (invoice.getClient() == null || invoice.getClient().getEmail() == null) {
            return ResponseEntity.badRequest().build();
        }
        emailService.sendAdHocMessageToClient(
                invoice.getClient().getEmail(),
                invoice.getClient().getFirstName(),
                invoice.getGarage().getName(),
                invoice.getInvoiceNumber(),
                request.getMessage(),
                invoice.getRepairOrder() != null && invoice.getRepairOrder().getVehicle() != null
                        && invoice.getRepairOrder().getVehicle().isCycle()
        );
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/credit-note")
    @Transactional
    public ResponseEntity<InvoiceResponse> createCreditNote(@PathVariable UUID garageId,
                                                             @PathVariable UUID id,
                                                             @RequestBody(required = false) com.monpetitatelier.dto.request.CreditNoteRequest req) {
        Invoice creditNote = invoiceService.createCreditNote(id, garageId, req);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(creditNote));
    }

    @PostMapping("/from-repair-order/{repairOrderId}")
    @Transactional
    public ResponseEntity<InvoiceResponse> createFromRepairOrder(@PathVariable UUID garageId,
                                                                  @PathVariable UUID repairOrderId) {
        RepairOrder order = repairOrderService.getRepairOrderById(repairOrderId, garageId);

        // Find linked quote if exists
        Quote linkedQuote = quoteRepository.findByRepairOrderId(order.getId()).orElse(null);

        Invoice invoice = Invoice.builder()
                .dueDate(LocalDate.now().plusDays(30))
                .status(InvoiceStatus.DRAFT)
                .client(order.getClient())
                .repairOrder(order)
                .quote(linkedQuote)
                .build();

        if (order.getLines() != null) {
            List<InvoiceLine> invoiceLines = order.getLines().stream()
                    .map(roLine -> {
                        BigDecimal totalHt = roLine.getTotalHt() != null ? roLine.getTotalHt() : roLine.getTotalPrice();
                        BigDecimal tvaRate = roLine.getTvaRate() != null
                                ? roLine.getTvaRate()
                                : (order.getGarage() != null ? order.getGarage().getDefaultTvaRate() : new BigDecimal("20.00"));
                        BigDecimal totalTtc = roLine.getTotalTtc() != null
                                ? roLine.getTotalTtc()
                                : totalHt.add(totalHt.multiply(tvaRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
                        return InvoiceLine.builder()
                                .description(roLine.getDescription())
                                .quantity(roLine.getQuantity())
                                .unitPriceHt(roLine.getUnitPrice())
                                .tvaRate(tvaRate)
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .invoice(invoice)
                                .build();
                    })
                    .collect(Collectors.toList());
            invoice.setLines(invoiceLines);

            BigDecimal totalHt = invoiceLines.stream().map(InvoiceLine::getTotalHt).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalTtc = invoiceLines.stream().map(InvoiceLine::getTotalTtc).reduce(BigDecimal.ZERO, BigDecimal::add);
            invoice.setTotalHt(totalHt);
            invoice.setTotalTtc(totalTtc);
            invoice.setTotalTva(totalTtc.subtract(totalHt));
        }

        Invoice saved = invoiceService.createInvoice(garageId, invoice);

        // Mark repair order as invoiced
        repairOrderService.updateStatus(repairOrderId, garageId, RepairOrderStatus.INVOICED, null);

        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PostMapping("/from-quote/{quoteId}")
    @Transactional
    public ResponseEntity<InvoiceResponse> createFromQuote(@PathVariable UUID garageId,
                                                            @PathVariable UUID quoteId) {
        Quote quote = quoteService.getQuoteById(quoteId, garageId);

        if (quote.getStatus() != QuoteStatus.ACCEPTED) {
            throw new com.monpetitatelier.exception.BadRequestException(
                    "Seul un devis accepté par le client peut être converti en facture. Statut actuel : " + quote.getStatus());
        }

        Invoice invoice = Invoice.builder()
                .dueDate(LocalDate.now().plusDays(30))
                .status(InvoiceStatus.DRAFT)
                .client(quote.getClient())
                .quote(quote)
                .appointment(quote.getAppointment())
                .build();

        if (quote.getLines() != null) {
            List<InvoiceLine> invoiceLines = quote.getLines().stream()
                    .map(ql -> InvoiceLine.builder()
                            .description(ql.getDescription())
                            .quantity(ql.getQuantity())
                            .unitPriceHt(ql.getUnitPriceHt())
                            .tvaRate(ql.getTvaRate())
                            .totalHt(ql.getTotalHt())
                            .totalTtc(ql.getTotalTtc())
                            .invoice(invoice)
                            .build())
                    .collect(Collectors.toList());
            invoice.setLines(invoiceLines);

            invoice.setTotalHt(quote.getTotalHt());
            invoice.setTotalTtc(quote.getTotalTtc());
            invoice.setTotalTva(quote.getTotalTva());
        }

        Invoice saved = invoiceService.createInvoice(garageId, invoice);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    private InvoiceResponse mapToResponse(Invoice invoice) {
        return mapToResponseWithCreditNote(invoice, null);
    }

    private InvoiceResponse mapToResponseWithCreditNote(Invoice invoice, Invoice creditNoteObj) {
        List<InvoiceLineResponse> lineResponses = invoice.getLines() != null
                ? invoice.getLines().stream()
                        .map(this::mapToLineResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        String displayNumber = invoice.getInvoiceNumber() != null
                ? invoice.getInvoiceNumber()
                : (invoice.getType() == InvoiceType.CREDIT_NOTE ? "Avoir brouillon" : "Brouillon");

        List<com.monpetitatelier.entity.InvoicePayment> payments = invoiceService.getPayments(invoice.getId());
        java.util.Set<UUID> cancelledPayments = payments.stream()
                .filter(p -> p.getReversalOf() != null)
                .map(p -> p.getReversalOf().getId())
                .collect(Collectors.toSet());
        List<com.monpetitatelier.dto.response.PaymentResponse> paymentResponses = payments.stream()
                        .map(p -> com.monpetitatelier.dto.response.PaymentResponse.builder()
                                .id(p.getId())
                                .amount(p.getAmount())
                                .paymentDate(p.getPaymentDate())
                                .paymentMethod(p.getPaymentMethod() != null ? p.getPaymentMethod().name() : null)
                                .note(p.getNote())
                                .reversal(p.getReversalOf() != null)
                                .cancelled(cancelledPayments.contains(p.getId()))
                                .build())
                        .collect(Collectors.toList());

        java.math.BigDecimal totalPaid = paymentResponses.stream()
                .map(com.monpetitatelier.dto.response.PaymentResponse::getAmount)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        java.math.BigDecimal remaining = (invoice.getTotalTtc() != null
                ? invoice.getTotalTtc() : java.math.BigDecimal.ZERO).subtract(totalPaid);

        return InvoiceResponse.builder()
                .id(invoice.getId())
                .invoiceNumber(displayNumber)
                .status(invoice.getStatus().name())
                .type(invoice.getType() != null ? invoice.getType().name() : InvoiceType.INVOICE.name())
                .issueDate(invoice.getIssueDate())
                .dueDate(invoice.getDueDate())
                .totalHt(invoice.getTotalHt())
                .totalTva(invoice.getTotalTva())
                .totalTtc(invoice.getTotalTtc())
                .notes(invoice.getNotes())
                .operationCategory(invoice.getOperationCategory() != null ? invoice.getOperationCategory().name() : null)
                .clientFullName(invoice.getClient() != null
                        ? invoice.getClient().getFirstName() + " " + invoice.getClient().getLastName()
                        : null)
                .clientId(invoice.getClient() != null ? invoice.getClient().getId() : null)
                .vehicleInfo(invoice.getRepairOrder() != null && invoice.getRepairOrder().getVehicle() != null
                        ? invoice.getRepairOrder().getVehicle().getDisplayLabel()
                        : (invoice.getAppointment() != null && invoice.getAppointment().getVehicle() != null
                        ? invoice.getAppointment().getVehicle().getDisplayLabel()
                        : null))
                .repairOrderId(invoice.getRepairOrder() != null ? invoice.getRepairOrder().getId() : null)
                .repairOrderNumber(invoice.getRepairOrder() != null ? invoice.getRepairOrder().getOrderNumber() : null)
                .quoteId(invoice.getQuote() != null ? invoice.getQuote().getId() : null)
                .appointmentId(invoice.getRepairOrder() != null && invoice.getRepairOrder().getAppointment() != null
                        ? invoice.getRepairOrder().getAppointment().getId()
                        : (invoice.getQuote() != null && invoice.getQuote().getAppointment() != null
                        ? invoice.getQuote().getAppointment().getId()
                        : (invoice.getAppointment() != null ? invoice.getAppointment().getId() : null)))
                .quoteNumber(invoice.getQuote() != null ? invoice.getQuote().getQuoteNumber() : null)
                .paymentDate(invoice.getPaymentDate())
                .paymentMethod(invoice.getPaymentMethod() != null ? invoice.getPaymentMethod().name() : null)
                .depositAmount(invoice.getDepositAmount())
                .payments(paymentResponses)
                .remainingAmount(remaining)
                .creditNoteForInvoiceId(invoice.getCreditNoteForInvoice() != null ? invoice.getCreditNoteForInvoice().getId() : null)
                .creditNoteForInvoiceNumber(invoice.getCreditNoteForInvoice() != null ? invoice.getCreditNoteForInvoice().getInvoiceNumber() : null)
                .creditNoteId(creditNoteObj != null ? creditNoteObj.getId() : null)
                .creditNoteNumber(creditNoteObj != null
                        ? (creditNoteObj.getInvoiceNumber() != null ? creditNoteObj.getInvoiceNumber() : "brouillon")
                        : null)
                .lines(lineResponses)
                .createdAt(invoice.getCreatedAt())
                .build();
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable UUID garageId,
                                              @PathVariable UUID id) {
        Invoice invoice = invoiceService.getInvoiceById(id, garageId);
        if (invoice.getInvoiceNumber() == null) {
            return ResponseEntity.badRequest().build();
        }
        byte[] pdfBytes = pdfGeneratorService.generateInvoicePdf(invoice);

        String docType = invoice.getType() == InvoiceType.CREDIT_NOTE ? "Avoir" : "Facture";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", docType + "-" + invoice.getInvoiceNumber() + ".pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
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
