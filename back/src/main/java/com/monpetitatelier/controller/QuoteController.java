package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.AdHocMessageRequest;
import com.monpetitatelier.dto.request.QuoteRequest;
import com.monpetitatelier.dto.request.StatusUpdateRequest;
import com.monpetitatelier.service.NotificationTriggerService;
import jakarta.servlet.http.HttpServletRequest;
import com.monpetitatelier.dto.response.EmailDelivery;
import com.monpetitatelier.dto.response.QuoteLineResponse;
import com.monpetitatelier.dto.response.QuoteResponse;
import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.RepairOrder;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.entity.enums.GarageModule;
import com.monpetitatelier.security.RequiresModule;
import com.monpetitatelier.service.ClientService;
import com.monpetitatelier.service.EmailService;
import com.monpetitatelier.service.GarageManagementService;
import com.monpetitatelier.service.MagicLinkService;
import com.monpetitatelier.service.PdfGeneratorService;
import com.monpetitatelier.service.QuoteService;
import com.monpetitatelier.service.RepairOrderService;
import com.monpetitatelier.service.VehicleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/quotes")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
@PreAuthorize("@garageAccessValidator.hasAccess(authentication, #garageId)")
@RequiresModule(GarageModule.COMMERCIAL)
public class QuoteController {

    private final QuoteService quoteService;
    private final com.monpetitatelier.service.AppointmentPriceService appointmentPriceService;
    private final PdfGeneratorService pdfGeneratorService;
    private final ClientService clientService;
    private final VehicleService vehicleService;
    private final RepairOrderService repairOrderService;
    private final InvoiceRepository invoiceRepository;
    private final AppointmentRepository appointmentRepository;
    private final GarageManagementService garageManagementService;
    private final EmailService emailService;
    private final MagicLinkService magicLinkService;
    private final NotificationTriggerService notificationTriggerService;

    @GetMapping
    public ResponseEntity<Page<QuoteResponse>> listQuotes(@PathVariable UUID garageId,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        Page<Quote> quotes = quoteService.getQuotes(garageId, PageRequest.of(page, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt")));
        Page<QuoteResponse> responses = quotes.map(this::mapToResponse);
        return ResponseEntity.ok(responses);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteQuote(@PathVariable UUID garageId,
                                             @PathVariable UUID id) {
        quoteService.deleteQuote(id, garageId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ResponseEntity<QuoteResponse> getQuote(@PathVariable UUID garageId,
                                                  @PathVariable UUID id) {
        Quote quote = quoteService.getQuoteById(id, garageId);
        return ResponseEntity.ok(mapToResponse(quote));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<QuoteResponse> createQuote(@PathVariable UUID garageId,
                                                     @Valid @RequestBody QuoteRequest request) {
        Quote quote = Quote.builder()
                .validUntil(request.getValidUntil())
                .notes(request.getNotes())
                .status(QuoteStatus.DRAFT)
                .build();

        if (request.getClientId() != null) {
            quote.setClient(clientService.getClientById(request.getClientId(), garageId));
        }
        if (request.getVehicleId() != null) {
            quote.setVehicle(vehicleService.getVehicleById(request.getVehicleId(), garageId));
        }

        if (request.getLines() != null) {
            List<QuoteLine> lines = request.getLines().stream()
                    .map(lineReq -> {
                        BigDecimal resolvedTvaRate = lineReq.getTvaRate() != null
                                ? lineReq.getTvaRate()
                                : garageManagementService.getGarageById(garageId).getDefaultTvaRate();
                        BigDecimal totalHt = com.monpetitatelier.util.MoneyMath.lineHt(
                                lineReq.getUnitPriceHt(), lineReq.getQuantity());
                        BigDecimal tvaAmount = totalHt.multiply(resolvedTvaRate)
                                .divide(BigDecimal.valueOf(100));
                        BigDecimal totalTtc = totalHt.add(tvaAmount);

                        return QuoteLine.builder()
                                .description(lineReq.getDescription())
                                .quantity(lineReq.getQuantity())
                                .unitPriceHt(lineReq.getUnitPriceHt())
                                .tvaRate(resolvedTvaRate)
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .lineType(lineReq.getLineType() != null ? lineReq.getLineType() : "PART")
                                .quote(quote)
                                .build();
                    })
                    .collect(Collectors.toList());
            quote.setLines(lines);
        }

        Quote saved = quoteService.createQuote(garageId, quote);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<QuoteResponse> updateQuote(@PathVariable UUID garageId,
                                                      @PathVariable UUID id,
                                                      @Valid @RequestBody QuoteRequest request) {
        Quote quote = Quote.builder()
                .validUntil(request.getValidUntil())
                .notes(request.getNotes())
                .build();

        if (request.getLines() != null) {
            List<QuoteLine> lines = request.getLines().stream()
                    .map(lineReq -> {
                        BigDecimal resolvedTvaRate = lineReq.getTvaRate() != null
                                ? lineReq.getTvaRate()
                                : garageManagementService.getGarageById(garageId).getDefaultTvaRate();
                        BigDecimal totalHt = com.monpetitatelier.util.MoneyMath.lineHt(
                                lineReq.getUnitPriceHt(), lineReq.getQuantity());
                        BigDecimal tvaAmount = totalHt.multiply(resolvedTvaRate)
                                .divide(BigDecimal.valueOf(100));
                        BigDecimal totalTtc = totalHt.add(tvaAmount);

                        return QuoteLine.builder()
                                .description(lineReq.getDescription())
                                .quantity(lineReq.getQuantity())
                                .unitPriceHt(lineReq.getUnitPriceHt())
                                .tvaRate(resolvedTvaRate)
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .lineType(lineReq.getLineType() != null ? lineReq.getLineType() : "PART")
                                .quote(quote)
                                .build();
                    })
                    .collect(Collectors.toList());
            quote.setLines(lines);
        }

        Quote updated = quoteService.updateQuote(id, garageId, quote);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public ResponseEntity<QuoteResponse> updateStatus(@PathVariable UUID garageId,
                                                      @PathVariable UUID id,
                                                      @RequestParam QuoteStatus status,
                                                      @RequestBody(required = false) StatusUpdateRequest request,
                                                      HttpServletRequest httpRequest) {
        String signatureIp = null;
        String signatureUserAgent = null;
        if (status == QuoteStatus.ACCEPTED) {
            String forwarded = httpRequest.getHeader("X-Forwarded-For");
            signatureIp = (forwarded != null && !forwarded.isBlank())
                    ? forwarded.split(",")[0].trim()
                    : httpRequest.getRemoteAddr();
            signatureUserAgent = httpRequest.getHeader("User-Agent");
        }
        Quote quote = quoteService.updateQuoteStatus(id, garageId, status,
                request != null ? request.getClientSignatureDataUrl() : null,
                signatureIp, signatureUserAgent);
        try {
            if (status == QuoteStatus.ACCEPTED) {
                notificationTriggerService.notifyQuoteAccepted(quote);
            } else if (status == QuoteStatus.REFUSED) {
                notificationTriggerService.notifyQuoteRefused(quote);
            }
        } catch (Exception e) {
            log.warn("Notification devis non envoyée pour quote={}: {}", quote.getId(), e.getMessage());
        }
        return ResponseEntity.ok(mapToResponse(quote));
    }

    @PostMapping("/{id}/send-email")
    @Transactional
    public ResponseEntity<QuoteResponse> sendQuoteByEmail(@PathVariable UUID garageId,
                                                           @PathVariable UUID id) {
        Quote quote = quoteService.markAsSent(id, garageId);
        EmailDelivery delivery = EmailDelivery.NO_ADDRESS;
        if (hasEmail(quote)) {
            try {
                byte[] pdf = pdfGeneratorService.generateQuotePdf(quote);
                String signLink = magicLinkService.createMagicLink(
                        com.monpetitatelier.entity.enums.MagicLinkType.SIGN_QUOTE,
                        quote.getId(), quote.getClient(), quote.getGarage(), 168);
                String viewLink = magicLinkService.createMagicLink(
                        com.monpetitatelier.entity.enums.MagicLinkType.VIEW_QUOTE,
                        quote.getId(), quote.getClient(), quote.getGarage(), 168);
                String totalTtc = quote.getTotalTtc() != null ? String.format("%.2f", quote.getTotalTtc()) : "0.00";
                String validUntil = quote.getValidUntil() != null ? quote.getValidUntil().toString() : "-";
                emailService.sendQuoteWithPdfEmail(
                        quote.getClient().getEmail(),
                        quote.getClient().getFirstName() != null ? quote.getClient().getFirstName() : "Client",
                        quote.getGarage().getName(),
                        quote.getQuoteNumber(), totalTtc, validUntil,
                        signLink, viewLink, pdf);
                delivery = EmailDelivery.SENT;
            } catch (Exception e) {
                delivery = EmailDelivery.FAILED;
                log.warn("Could not send quote email for quote={}: {}", quote.getId(), e.getMessage());
            }
        }
        QuoteResponse response = mapToResponse(quote);
        response.setEmailDelivery(delivery);
        return ResponseEntity.ok(response);
    }

    private static boolean hasEmail(Quote quote) {
        return quote.getClient() != null && quote.getClient().getEmail() != null
                && !quote.getClient().getEmail().isBlank();
    }

    @PostMapping("/{id}/message")
    @Transactional
    public ResponseEntity<Void> sendAdHocMessage(@PathVariable UUID garageId,
                                                  @PathVariable UUID id,
                                                  @Valid @RequestBody AdHocMessageRequest request) {
        Quote quote = quoteService.getQuoteById(id, garageId);
        if (quote.getClient() == null || quote.getClient().getEmail() == null) {
            return ResponseEntity.badRequest().build();
        }
        emailService.sendAdHocMessageToClient(
                quote.getClient().getEmail(),
                quote.getClient().getFirstName(),
                quote.getGarage().getName(),
                quote.getQuoteNumber(),
                request.getMessage(),
                quote.getVehicle() != null && quote.getVehicle().isCycle()
        );
        return ResponseEntity.ok().build();
    }

    @PostMapping("/from-repair-order/{repairOrderId}")
    @Transactional
    public ResponseEntity<QuoteResponse> createFromRepairOrder(@PathVariable UUID garageId,
                                                                @PathVariable UUID repairOrderId) {
        RepairOrder order = repairOrderService.getRepairOrderById(repairOrderId, garageId);

        Quote quote = Quote.builder()
                .validUntil(LocalDate.now().plusDays(30))
                .status(QuoteStatus.DRAFT)
                .client(order.getClient())
                .vehicle(order.getVehicle())
                .repairOrder(order)
                .build();

        // Convert OR lines to quote lines
        if (order.getLines() != null) {
            List<QuoteLine> quoteLines = order.getLines().stream()
                    .map(roLine -> {
                        BigDecimal tvaRate = roLine.getTvaRate() != null
                                ? roLine.getTvaRate()
                                : (order.getGarage() != null ? order.getGarage().getDefaultTvaRate() : new BigDecimal("20.00"));
                        BigDecimal totalHt = roLine.getTotalHt() != null ? roLine.getTotalHt() : roLine.getTotalPrice();
                        BigDecimal totalTtc = roLine.getTotalTtc() != null
                                ? roLine.getTotalTtc()
                                : totalHt.add(totalHt.multiply(tvaRate).divide(BigDecimal.valueOf(100)));

                        return QuoteLine.builder()
                                .description(roLine.getDescription())
                                .quantity(roLine.getQuantity())
                                .unitPriceHt(roLine.getUnitPrice())
                                .tvaRate(tvaRate)
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .lineType(roLine.getLineType())
                                .quote(quote)
                                .build();
                    })
                    .collect(Collectors.toList());
            quote.setLines(quoteLines);
        }

        Quote saved = quoteService.createQuote(garageId, quote);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PostMapping("/{id}/duplicate")
    @Transactional
    public ResponseEntity<QuoteResponse> duplicateQuote(@PathVariable UUID garageId,
                                                         @PathVariable UUID id) {
        Quote duplicate = quoteService.duplicateQuote(id, garageId);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(duplicate));
    }

    @PostMapping("/{id}/revise")
    @Transactional
    public ResponseEntity<QuoteResponse> reviseQuote(@PathVariable UUID garageId, @PathVariable UUID id) {
        Quote revision = quoteService.reviseQuote(id, garageId);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(revision));
    }

    @PostMapping("/from-appointment/{appointmentId}")
    @Transactional
    public ResponseEntity<QuoteResponse> createFromAppointment(@PathVariable UUID garageId,
                                                               @PathVariable UUID appointmentId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(appointmentId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));

        Quote quote = Quote.builder()
                .status(QuoteStatus.DRAFT)
                .garage(appointment.getGarage())
                .client(appointment.getClient())
                .vehicle(appointment.getVehicle())
                .appointment(appointment)
                .validUntil(LocalDate.now().plusDays(30))
                .build();
        appointmentPriceService.addServiceLine(quote, appointment);

        Quote saved = quoteService.createQuote(garageId, quote);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    private QuoteResponse mapToResponse(Quote quote) {
        List<QuoteLineResponse> lineResponses = quote.getLines() != null
                ? quote.getLines().stream()
                        .map(this::mapToLineResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        // Look up linked invoice
        Optional<Invoice> linkedInvoice = invoiceRepository.findByQuoteId(quote.getId());

        Optional<Quote> revisedBy = quote.getStatus() == QuoteStatus.CANCELLED
                ? quoteService.findRevision(quote.getId()) : Optional.empty();

        return QuoteResponse.builder()
                .revisionOfId(quote.getRevisionOf() != null ? quote.getRevisionOf().getId() : null)
                .revisionOfNumber(quote.getRevisionOf() != null ? quote.getRevisionOf().getQuoteNumber() : null)
                .revisedById(revisedBy.map(Quote::getId).orElse(null))
                .revisedByNumber(revisedBy.map(Quote::getQuoteNumber).orElse(null))
                .id(quote.getId())
                .quoteNumber(quote.getQuoteNumber())
                .status(quote.getStatus().name())
                .validUntil(quote.getValidUntil())
                .signedAt(quote.getSignedAt())
                .totalHt(quote.getTotalHt())
                .totalTva(quote.getTotalTva())
                .totalTtc(quote.getTotalTtc())
                .notes(quote.getNotes())
                .complementary(quote.isComplementary())
                .linesAddedToOrderAt(quote.getLinesAddedToOrderAt())
                .requestedByClient(quote.isRequestedByClient())
                .clientRequestMessage(quote.getClientRequestMessage())
                .refusalReason(quote.getRefusalReason())
                .clientSignatureUrl(quote.getClientSignatureUrl())
                .clientId(quote.getClient() != null ? quote.getClient().getId() : null)
                .clientFullName(quote.getClient() != null
                        ? quote.getClient().getFirstName() + " " + quote.getClient().getLastName()
                        : null)
                .clientPhone(quote.getClient() != null ? quote.getClient().getPhone() : null)
                .clientEmail(quote.getClient() != null ? quote.getClient().getEmail() : null)
                .vehicleId(quote.getVehicle() != null ? quote.getVehicle().getId() : null)
                .vehicleInfo(quote.getVehicle() != null
                        ? quote.getVehicle().getDisplayLabel()
                        : null)
                .repairOrderNumber(quote.getRepairOrder() != null ? quote.getRepairOrder().getOrderNumber() : null)
                .repairOrderId(quote.getRepairOrder() != null ? quote.getRepairOrder().getId() : null)
                .linkedInvoiceNumber(linkedInvoice.map(Invoice::getInvoiceNumber).orElse(null))
                .linkedInvoiceId(linkedInvoice.map(Invoice::getId).orElse(null))
                .appointmentId(quote.getAppointment() != null ? quote.getAppointment().getId() : null)
                .lines(lineResponses)
                .createdAt(quote.getCreatedAt())
                .build();
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable UUID garageId,
                                              @PathVariable UUID id) {
        Quote quote = quoteService.getQuoteById(id, garageId);
        byte[] pdfBytes = pdfGeneratorService.generateQuotePdf(quote);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "Devis-" + quote.getQuoteNumber() + ".pdf");

        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfBytes);
    }

    private QuoteLineResponse mapToLineResponse(QuoteLine line) {
        return QuoteLineResponse.builder()
                .id(line.getId())
                .description(line.getDescription())
                .quantity(line.getQuantity())
                .unitPriceHt(line.getUnitPriceHt())
                .tvaRate(line.getTvaRate())
                .totalHt(line.getTotalHt())
                .totalTtc(line.getTotalTtc())
                .lineType(line.getLineType())
                .build();
    }
}
