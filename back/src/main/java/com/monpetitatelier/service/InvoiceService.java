package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.PaymentMethod;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoiceRepository;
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
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final GarageRepository garageRepository;

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    @Transactional
    public synchronized Invoice createInvoice(UUID garageId, Invoice invoice) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        invoice.setGarage(garage);
        invoice.setInvoiceNumber(generateInvoiceNumber(garageId));
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.setIssueDate(LocalDate.now());

        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Créée {} garage={}", saved.getInvoiceNumber(), garageId);
        return saved;
    }

    public Invoice getInvoiceById(UUID id, UUID garageId) {
        return invoiceRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", id));
    }

    public Page<Invoice> getInvoices(UUID garageId, Pageable pageable) {
        return invoiceRepository.findByGarageId(garageId, pageable);
    }

    @Transactional
    public Invoice updateInvoiceStatus(UUID id, UUID garageId, InvoiceStatus status) {
        Invoice invoice = getInvoiceById(id, garageId);
        invoice.setStatus(status);
        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Statut {} → {} garage={}", saved.getInvoiceNumber(), status, garageId);
        return saved;
    }

    public List<Invoice> getClientInvoices(UUID clientId) {
        return invoiceRepository.findByClientId(clientId);
    }

    @Transactional
    public Invoice applyDeposit(UUID id, UUID garageId, BigDecimal depositAmount, String paymentMethod) {
        Invoice invoice = getInvoiceById(id, garageId);
        if (depositAmount == null || depositAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Le montant de l'acompte doit être supérieur à 0.");
        }
        if (invoice.getStatus() != InvoiceStatus.ISSUED
                && invoice.getStatus() != InvoiceStatus.OVERDUE
                && invoice.getStatus() != InvoiceStatus.PARTIALLY_PAID) {
            throw new IllegalStateException("Deposit only allowed on ISSUED, OVERDUE or PARTIALLY_PAID invoices");
        }
        BigDecimal existing = invoice.getDepositAmount() != null ? invoice.getDepositAmount() : BigDecimal.ZERO;
        BigDecimal newTotal = existing.add(depositAmount);
        if (invoice.getTotalTtc() != null && newTotal.compareTo(invoice.getTotalTtc()) > 0) {
            BigDecimal remaining = invoice.getTotalTtc().subtract(existing);
            throw new BadRequestException("Le montant de l'acompte dépasse le reste à payer (" + remaining + " €).");
        }
        invoice.setDepositAmount(newTotal);
        if (newTotal.compareTo(invoice.getTotalTtc()) >= 0) {
            invoice.setStatus(InvoiceStatus.PAID);
            invoice.setPaymentMethod(paymentMethod != null ? PaymentMethod.valueOf(paymentMethod) : null);
            invoice.setPaymentDate(LocalDate.now());
        } else {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
        }
        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Acompte {} €→ {} total={} € status={} garage={}",
                depositAmount, saved.getInvoiceNumber(), saved.getDepositAmount(), saved.getStatus(), garageId);
        return saved;
    }

    private String generateInvoiceNumber(UUID garageId) {
        String monthPart = LocalDate.now().format(MONTH_FORMAT);
        String pattern = "FA-" + monthPart + "%";

        List<String> existingNumbers = invoiceRepository.findInvoiceNumbersByGarageIdAndPattern(garageId, pattern);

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
        return String.format("FA-%s-%04d", monthPart, nextSequence);
    }
}
