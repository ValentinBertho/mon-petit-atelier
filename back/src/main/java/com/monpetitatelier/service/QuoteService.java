package com.monpetitatelier.service;

import com.monpetitatelier.entity.Client;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.QuoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class QuoteService {

    private final QuoteRepository quoteRepository;
    private final GarageRepository garageRepository;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Transactional
    public Quote createQuote(UUID garageId, Quote quote) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        quote.setGarage(garage);
        quote.setQuoteNumber(generateQuoteNumber(garageId));
        quote.setStatus(QuoteStatus.DRAFT);
        calculateQuoteTotals(quote);

        return quoteRepository.save(quote);
    }

    @Transactional
    public void deleteQuote(UUID id, UUID garageId) {
        Quote quote = getQuoteById(id, garageId);
        quoteRepository.delete(quote);
    }

    public Quote getQuoteById(UUID id, UUID garageId) {
        return quoteRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", "id", id));
    }

    public Page<Quote> getQuotes(UUID garageId, Pageable pageable) {
        return quoteRepository.findByGarageId(garageId, pageable);
    }

    @Transactional
    public Quote updateQuote(UUID id, UUID garageId, Quote updates) {
        Quote quote = getQuoteById(id, garageId);

        if (quote.getStatus() == QuoteStatus.ACCEPTED) {
            throw new BadRequestException("Impossible de modifier un devis déjà validé");
        }

        if (updates.getValidUntil() != null) {
            quote.setValidUntil(updates.getValidUntil());
        }
        if (updates.getNotes() != null) {
            quote.setNotes(updates.getNotes());
        }
        if (updates.getLines() != null && !updates.getLines().isEmpty()) {
            quote.getLines().clear();
            for (QuoteLine line : updates.getLines()) {
                line.setQuote(quote);
                quote.getLines().add(line);
            }
        }

        calculateQuoteTotals(quote);
        return quoteRepository.save(quote);
    }

    @Transactional
    public Quote updateQuoteStatus(UUID id, UUID garageId, QuoteStatus status, String clientSignatureDataUrl) {
        Quote quote = getQuoteById(id, garageId);
        if (status == QuoteStatus.ACCEPTED && (clientSignatureDataUrl == null || clientSignatureDataUrl.isBlank())) {
            throw new BadRequestException("La signature client est obligatoire pour valider le devis");
        }
        if (status == QuoteStatus.ACCEPTED) {
            quote.setClientSignatureUrl(clientSignatureDataUrl);
        }
        quote.setStatus(status);
        return quoteRepository.save(quote);
    }

    public void calculateQuoteTotals(Quote quote) {
        BigDecimal totalHt = BigDecimal.ZERO;
        BigDecimal totalTva = BigDecimal.ZERO;
        BigDecimal totalTtc = BigDecimal.ZERO;

        if (quote.getLines() != null) {
            for (QuoteLine line : quote.getLines()) {
                if (line.getTotalHt() != null) {
                    totalHt = totalHt.add(line.getTotalHt());
                }
                if (line.getTotalTtc() != null) {
                    totalTtc = totalTtc.add(line.getTotalTtc());
                }
            }
        }

        totalTva = totalTtc.subtract(totalHt);

        quote.setTotalHt(totalHt);
        quote.setTotalTva(totalTva);
        quote.setTotalTtc(totalTtc);
    }

    private String generateQuoteNumber(UUID garageId) {
        String datePart = LocalDate.now().format(DATE_FORMAT);
        String pattern = "DEV-" + datePart + "%";

        List<String> existingNumbers = quoteRepository.findQuoteNumbersByGarageIdAndPattern(garageId, pattern);

        int maxSequence = 0;
        for (String number : existingNumbers) {
            try {
                String sequencePart = number.substring(number.lastIndexOf('-') + 1);
                int sequence = Integer.parseInt(sequencePart);
                maxSequence = Math.max(maxSequence, sequence);
            } catch (Exception e) {
                // Ignore malformed numbers
            }
        }

        int nextSequence = maxSequence + 1;
        return String.format("DEV-%s-%04d", datePart, nextSequence);
    }
}
