package com.monpetitatelier.service;

import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final GarageRepository garageRepository;

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");
    private static final AtomicInteger SEQUENCE = new AtomicInteger(1);

    @Transactional
    public Invoice createInvoice(UUID garageId, Invoice invoice) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        invoice.setGarage(garage);
        invoice.setInvoiceNumber(generateInvoiceNumber());
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.setIssueDate(LocalDate.now());

        return invoiceRepository.save(invoice);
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
        return invoiceRepository.save(invoice);
    }

    public List<Invoice> getClientInvoices(UUID clientId) {
        return invoiceRepository.findByClientId(clientId);
    }

    private String generateInvoiceNumber() {
        String monthPart = LocalDate.now().format(MONTH_FORMAT);
        int seq = SEQUENCE.getAndIncrement();
        return String.format("FA-%s-%04d", monthPart, seq);
    }
}
