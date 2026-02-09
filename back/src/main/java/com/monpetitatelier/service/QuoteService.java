package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.enums.QuoteStatus;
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
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
public class QuoteService {

    private final QuoteRepository quoteRepository;
    private final GarageRepository garageRepository;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final AtomicInteger SEQUENCE = new AtomicInteger(1);

    @Transactional
    public Quote createQuote(UUID garageId, Quote quote) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        quote.setGarage(garage);
        quote.setQuoteNumber(generateQuoteNumber());
        quote.setStatus(QuoteStatus.DRAFT);
        calculateQuoteTotals(quote);

        return quoteRepository.save(quote);
    }

    public Quote getQuoteById(UUID id, UUID garageId) {
        return quoteRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote", "id", id));
    }

    public Page<Quote> getQuotes(UUID garageId, Pageable pageable) {
        return quoteRepository.findByGarageId(garageId, pageable);
    }

    @Transactional
    public Quote updateQuoteStatus(UUID id, UUID garageId, QuoteStatus status) {
        Quote quote = getQuoteById(id, garageId);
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

    private String generateQuoteNumber() {
        String datePart = LocalDate.now().format(DATE_FORMAT);
        int seq = SEQUENCE.getAndIncrement();
        return String.format("DEV-%s-%04d", datePart, seq);
    }
}
