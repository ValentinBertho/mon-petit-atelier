package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Quote;
import com.monpetitatelier.entity.QuoteLine;
import com.monpetitatelier.entity.enums.QuoteStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.QuoteRepository;
import com.monpetitatelier.util.AuditAction;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
public class QuoteService {

    private final QuoteRepository quoteRepository;
    private final GarageRepository garageRepository;
    private final AuditLogService auditLogService;
    private final RepairOrderService repairOrderService;

    @PersistenceContext
    private EntityManager entityManager;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @Transactional
    public Quote createQuote(UUID garageId, Quote quote) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        quote.setGarage(garage);
        quote.setQuoteNumber(generateQuoteNumber(garageId));
        quote.setStatus(QuoteStatus.DRAFT);
        calculateQuoteTotals(quote);

        Quote saved = quoteRepository.save(quote);
        log.info("[DEVIS] Créé {} garage={}", saved.getQuoteNumber(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.QUOTE_CREATED, AuditAction.ENTITY_QUOTE,
                saved.getId().toString(),
                String.format("Devis %s créé (%s € TTC) — garage=%s",
                        saved.getQuoteNumber(), saved.getTotalTtc(), garageId));
        return saved;
    }

    @Transactional
    public void deleteQuote(UUID id, UUID garageId) {
        Quote quote = getQuoteById(id, garageId);
        String number = quote.getQuoteNumber();
        quoteRepository.delete(quote);
        log.info("[DEVIS] Supprimé id={} garage={}", id, garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.QUOTE_DELETED, AuditAction.ENTITY_QUOTE,
                id.toString(), String.format("Devis %s supprimé — garage=%s", number, garageId));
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

        if (quote.getStatus() != QuoteStatus.DRAFT) {
            throw new BadRequestException("Impossible de modifier un devis déjà envoyé ou validé");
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
        Quote saved = quoteRepository.save(quote);
        log.info("[DEVIS] Mis à jour {} garage={}", saved.getQuoteNumber(), garageId);
        return saved;
    }

    @Transactional
    public Quote duplicateQuote(UUID id, UUID garageId) {
        Quote original = getQuoteById(id, garageId);
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        Quote copy = copyAsDraft(original, garage);
        calculateQuoteTotals(copy);
        Quote saved = quoteRepository.save(copy);
        log.info("[DEVIS] Dupliqué {} → {} garage={}", original.getQuoteNumber(), saved.getQuoteNumber(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.QUOTE_CREATED, AuditAction.ENTITY_QUOTE,
                saved.getId().toString(),
                String.format("Devis %s créé par duplication de %s (%s € TTC) — garage=%s",
                        saved.getQuoteNumber(), original.getQuoteNumber(), saved.getTotalTtc(), garageId));
        return saved;
    }

    @Transactional(readOnly = true)
    public java.util.Optional<Quote> findRevision(UUID quoteId) {
        return quoteRepository.findFirstByRevisionOfId(quoteId);
    }

    private Quote copyAsDraft(Quote original, Garage garage) {
        Quote copy = Quote.builder()
                .garage(garage)
                .client(original.getClient())
                .vehicle(original.getVehicle())
                .status(QuoteStatus.DRAFT)
                .validUntil(LocalDate.now().plusDays(30))
                .notes(original.getNotes())
                .quoteNumber(generateQuoteNumber(garage.getId()))
                .build();

        if (original.getLines() != null) {
            for (QuoteLine line : original.getLines()) {
                QuoteLine newLine = QuoteLine.builder()
                        .description(line.getDescription())
                        .quantity(line.getQuantity())
                        .unitPriceHt(line.getUnitPriceHt())
                        .tvaRate(line.getTvaRate())
                        .totalHt(line.getTotalHt())
                        .totalTtc(line.getTotalTtc())
                        .lineType(line.getLineType())
                        .quote(copy)
                        .build();
                copy.getLines().add(newLine);
            }
        }
        return copy;
    }

    /**
     * Révise un devis déjà envoyé : il ne se modifie plus, on en crée donc un nouveau, en
     * brouillon, qui le remplace. L'ancien est annulé pour que le client ne puisse plus l'accepter.
     */
    @Transactional
    public Quote reviseQuote(UUID id, UUID garageId) {
        Quote original = getQuoteById(id, garageId);
        if (original.getStatus() != QuoteStatus.SENT && original.getStatus() != QuoteStatus.REFUSED
                && original.getStatus() != QuoteStatus.EXPIRED) {
            throw new BadRequestException("Seul un devis envoyé, refusé ou expiré peut être révisé");
        }
        if (quoteRepository.findFirstByRevisionOfId(id).isPresent()) {
            throw new BadRequestException("Ce devis a déjà été révisé");
        }
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        Quote revision = copyAsDraft(original, garage);
        revision.setRevisionOf(original);
        revision.setAppointment(original.getAppointment());
        calculateQuoteTotals(revision);
        Quote saved = quoteRepository.save(revision);

        QuoteStatus previous = original.getStatus();
        original.setStatus(QuoteStatus.CANCELLED);
        quoteRepository.save(original);

        log.info("[DEVIS] Révisé {} → {} garage={}", original.getQuoteNumber(), saved.getQuoteNumber(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.forQuoteStatus(QuoteStatus.CANCELLED), AuditAction.ENTITY_QUOTE,
                original.getId().toString(),
                String.format("Devis %s : %s → CANCELLED, remplacé par la révision %s — garage=%s",
                        original.getQuoteNumber(), previous, saved.getQuoteNumber(), garageId));
        auditLogService.logCurrentUser(garageId, AuditAction.QUOTE_CREATED, AuditAction.ENTITY_QUOTE,
                saved.getId().toString(),
                String.format("Devis %s créé en révision de %s (%s € TTC) — garage=%s",
                        saved.getQuoteNumber(), original.getQuoteNumber(), saved.getTotalTtc(), garageId));
        return saved;
    }

    @Transactional
    public Quote markAsSent(UUID id, UUID garageId) {
        Quote quote = getQuoteById(id, garageId);
        if (quote.getStatus() == QuoteStatus.DRAFT) {
            quote.setStatus(QuoteStatus.SENT);
        }
        quote.setSentAt(java.time.LocalDateTime.now());
        Quote saved = quoteRepository.save(quote);
        log.info("[DEVIS] Envoyé {} garage={}", saved.getQuoteNumber(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.QUOTE_SENT, AuditAction.ENTITY_QUOTE,
                saved.getId().toString(),
                String.format("Devis %s %s (%s € TTC) — garage=%s",
                        saved.getQuoteNumber(),
                        saved.getClient() != null && saved.getClient().getEmail() != null
                                && !saved.getClient().getEmail().isBlank()
                                ? "envoyé au client" : "remis au client, sans e-mail",
                        saved.getTotalTtc(), garageId));
        return saved;
    }

    /** Voir {@link RepairOrderService#addAcceptedQuoteLines(Quote)}. */
    @Transactional
    public boolean addAcceptedLinesToOrder(Quote quote) {
        return repairOrderService.addAcceptedQuoteLines(quote);
    }

    @Transactional
    public Quote updateQuoteStatus(UUID id, UUID garageId, QuoteStatus status, String clientSignatureDataUrl,
                                    String signatureIp, String signatureUserAgent) {
        Quote quote = getQuoteById(id, garageId);
        if (status == QuoteStatus.ACCEPTED && (clientSignatureDataUrl == null || clientSignatureDataUrl.isBlank())) {
            throw new BadRequestException("La signature client est obligatoire pour valider le devis");
        }
        if (status == QuoteStatus.ACCEPTED) {
            quote.setClientSignatureUrl(clientSignatureDataUrl);
            quote.setSignatureIp(signatureIp);
            quote.setSignatureUserAgent(signatureUserAgent);
            quote.setSignedAt(java.time.LocalDateTime.now());
        }
        QuoteStatus previous = quote.getStatus();
        quote.setStatus(status);
        if (status == QuoteStatus.ACCEPTED) {
            repairOrderService.addAcceptedQuoteLines(quote);
        }
        Quote saved = quoteRepository.save(quote);
        log.info("[DEVIS] Statut mis à jour {} → {} garage={}", saved.getQuoteNumber(), status, garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.forQuoteStatus(status), AuditAction.ENTITY_QUOTE,
                saved.getId().toString(),
                String.format("Devis %s : %s → %s (%s € TTC) — garage=%s",
                        saved.getQuoteNumber(), previous, status, saved.getTotalTtc(), garageId));
        return saved;
    }

    public void calculateQuoteTotals(Quote quote) {
        BigDecimal totalHt = BigDecimal.ZERO;
        BigDecimal totalTtc = BigDecimal.ZERO;

        if (quote.getLines() != null) {
            for (QuoteLine line : quote.getLines()) {
                // Recalcul côté serveur : on ne fait pas confiance aux totaux envoyés par le front.
                BigDecimal lineHt = line.getUnitPriceHt() != null
                        ? com.monpetitatelier.util.MoneyMath.lineHt(line.getUnitPriceHt(), line.getQuantity())
                        : (line.getTotalHt() != null ? line.getTotalHt() : BigDecimal.ZERO);
                BigDecimal lineTtc = com.monpetitatelier.util.MoneyMath.lineTtc(lineHt, line.getTvaRate());
                line.setTotalHt(lineHt);
                line.setTotalTtc(lineTtc);
                totalHt = totalHt.add(lineHt);
                totalTtc = totalTtc.add(lineTtc);
            }
        }

        quote.setTotalHt(totalHt);
        quote.setTotalTtc(totalTtc);
        quote.setTotalTva(totalTtc.subtract(totalHt));
    }

    private String generateQuoteNumber(UUID garageId) {
        String dateKey = LocalDate.now().format(DATE_FORMAT);
        Number result = (Number) entityManager.createNativeQuery(
                "INSERT INTO quote_sequences (garage_id, date_key, next_val) " +
                "VALUES (?1, ?2, 1) " +
                "ON CONFLICT (garage_id, date_key) DO UPDATE " +
                "SET next_val = quote_sequences.next_val + 1 " +
                "RETURNING next_val")
                .setParameter(1, garageId)
                .setParameter(2, dateKey)
                .getSingleResult();
        return String.format("DEV-%s-%04d", dateKey, result.intValue());
    }
}
