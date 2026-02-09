package com.monpetitatelier.controller;

import com.monpetitatelier.dto.request.QuoteRequest;
import com.monpetitatelier.dto.response.QuoteLineResponse;
import com.monpetitatelier.dto.response.QuoteResponse;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.service.QuoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/garages/{garageId}/quotes")
@RequiredArgsConstructor
public class QuoteController {

    private final QuoteService quoteService;

    @GetMapping
    public ResponseEntity<Page<QuoteResponse>> listQuotes(@PathVariable UUID garageId,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        Page<Quote> quotes = quoteService.getQuotesByGarageId(garageId, PageRequest.of(page, size));
        Page<QuoteResponse> responses = quotes.map(this::mapToResponse);
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{id}")
    public ResponseEntity<QuoteResponse> getQuote(@PathVariable UUID garageId,
                                                  @PathVariable UUID id) {
        Quote quote = quoteService.getQuoteById(garageId, id);
        return ResponseEntity.ok(mapToResponse(quote));
    }

    @PostMapping
    public ResponseEntity<QuoteResponse> createQuote(@PathVariable UUID garageId,
                                                     @Valid @RequestBody QuoteRequest request) {
        Quote quote = Quote.builder()
                .validUntil(request.getValidUntil())
                .notes(request.getNotes())
                .status(QuoteStatus.DRAFT)
                .build();

        if (request.getLines() != null) {
            List<QuoteLine> lines = request.getLines().stream()
                    .map(lineReq -> {
                        BigDecimal totalHt = lineReq.getUnitPriceHt()
                                .multiply(BigDecimal.valueOf(lineReq.getQuantity()));
                        BigDecimal tvaAmount = totalHt.multiply(lineReq.getTvaRate())
                                .divide(BigDecimal.valueOf(100));
                        BigDecimal totalTtc = totalHt.add(tvaAmount);

                        return QuoteLine.builder()
                                .description(lineReq.getDescription())
                                .quantity(lineReq.getQuantity())
                                .unitPriceHt(lineReq.getUnitPriceHt())
                                .tvaRate(lineReq.getTvaRate())
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .quote(quote)
                                .build();
                    })
                    .collect(Collectors.toList());
            quote.setLines(lines);
        }

        Quote saved = quoteService.createQuote(garageId, quote, request.getClientId(), request.getVehicleId());
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(saved));
    }

    @PutMapping("/{id}")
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
                        BigDecimal totalHt = lineReq.getUnitPriceHt()
                                .multiply(BigDecimal.valueOf(lineReq.getQuantity()));
                        BigDecimal tvaAmount = totalHt.multiply(lineReq.getTvaRate())
                                .divide(BigDecimal.valueOf(100));
                        BigDecimal totalTtc = totalHt.add(tvaAmount);

                        return QuoteLine.builder()
                                .description(lineReq.getDescription())
                                .quantity(lineReq.getQuantity())
                                .unitPriceHt(lineReq.getUnitPriceHt())
                                .tvaRate(lineReq.getTvaRate())
                                .totalHt(totalHt)
                                .totalTtc(totalTtc)
                                .build();
                    })
                    .collect(Collectors.toList());
            quote.setLines(lines);
        }

        Quote updated = quoteService.updateQuote(garageId, id, quote);
        return ResponseEntity.ok(mapToResponse(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteQuote(@PathVariable UUID garageId,
                                            @PathVariable UUID id) {
        quoteService.deleteQuote(garageId, id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<QuoteResponse> updateStatus(@PathVariable UUID garageId,
                                                      @PathVariable UUID id,
                                                      @RequestParam QuoteStatus status) {
        Quote quote = quoteService.updateStatus(garageId, id, status);
        return ResponseEntity.ok(mapToResponse(quote));
    }

    private QuoteResponse mapToResponse(Quote quote) {
        List<QuoteLineResponse> lineResponses = quote.getLines() != null
                ? quote.getLines().stream()
                        .map(this::mapToLineResponse)
                        .collect(Collectors.toList())
                : Collections.emptyList();

        return QuoteResponse.builder()
                .id(quote.getId())
                .quoteNumber(quote.getQuoteNumber())
                .status(quote.getStatus().name())
                .validUntil(quote.getValidUntil())
                .totalHt(quote.getTotalHt())
                .totalTva(quote.getTotalTva())
                .totalTtc(quote.getTotalTtc())
                .notes(quote.getNotes())
                .clientFullName(quote.getClient() != null
                        ? quote.getClient().getFirstName() + " " + quote.getClient().getLastName()
                        : null)
                .vehicleInfo(quote.getVehicle() != null
                        ? quote.getVehicle().getBrand() + " " + quote.getVehicle().getModel()
                                + " - " + quote.getVehicle().getRegistrationNumber()
                        : null)
                .lines(lineResponses)
                .createdAt(quote.getCreatedAt())
                .build();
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
                .build();
    }
}
