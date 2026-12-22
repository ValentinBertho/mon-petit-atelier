package com.monpetitatelier.service;

import com.monpetitatelier.entity.Appointment;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoiceLine;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.AppointmentStatus;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.entity.enums.PaymentMethod;
import com.monpetitatelier.entity.enums.RepairOrderStatus;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ConflictException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.AppointmentRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoicePaymentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.repository.RepairOrderRepository;
import com.monpetitatelier.service.cash.CashJournalService;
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
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoicePaymentRepository invoicePaymentRepository;
    private final GarageRepository garageRepository;
    private final AuditLogService auditLogService;
    private final AppointmentRepository appointmentRepository;
    private final RepairOrderRepository repairOrderRepository;
    private final CashJournalService cashJournalService;

    @PersistenceContext
    private EntityManager entityManager;

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyyMM");

    /**
     * Rendez-vous que l'on peut facturer directement : terminé, du même client, sans OR en cours ni
     * facture existante, pour ne jamais facturer deux fois la même visite.
     */
    public Appointment getBillableAppointment(UUID appointmentId, UUID garageId, UUID clientId) {
        Appointment appointment = appointmentRepository.findByIdAndGarageId(appointmentId, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", "id", appointmentId));
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BadRequestException("Terminez le rendez-vous avant de le facturer.");
        }
        if (!appointment.getClient().getId().equals(clientId)) {
            throw new BadRequestException("Ce rendez-vous est celui d'un autre client.");
        }
        repairOrderRepository.findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(appointmentId, RepairOrderStatus.CANCELLED)
                .ifPresent(order -> {
                    throw new ConflictException("Ce rendez-vous a un ordre de réparation ("
                            + order.getOrderNumber() + ") : facturez-le depuis cet OR.");
                });
        invoiceRepository.findFirstByAppointmentIdAndStatusNotOrderByCreatedAtDesc(appointmentId, InvoiceStatus.CANCELLED)
                .ifPresent(existing -> {
                    throw new ConflictException(existing.getInvoiceNumber() != null
                            ? "Ce rendez-vous est déjà facturé (" + existing.getInvoiceNumber() + ")."
                            : "Ce rendez-vous a déjà une facture en brouillon.");
                });
        return appointment;
    }

    @Transactional
    public Invoice createInvoice(UUID garageId, Invoice invoice) {
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));

        invoice.setGarage(garage);
        // No number yet — assigned at issueInvoice() (DRAFT → ISSUED)
        invoice.setInvoiceNumber(null);
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoice.setIssueDate(null);

        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Brouillon créé id={} garage={}", saved.getId(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_CREATED, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("Brouillon de facture créé (%s € TTC)%s — garage=%s",
                        saved.getTotalTtc(), describeOrigin(saved), garageId));
        return saved;
    }

    @Transactional
    public Invoice issueInvoice(UUID id, UUID garageId) {
        cashJournalService.prepare(garageId);
        Invoice invoice = getInvoiceById(id, garageId);
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new BadRequestException("Seul un brouillon peut être finalisé (statut actuel : " + invoice.getStatus() + ").");
        }
        Garage garage = invoice.getGarage();
        if (garage.getSiret() == null || garage.getSiret().isBlank()) {
            throw new BadRequestException("Votre numéro SIRET doit être renseigné dans les Paramètres du garage avant de finaliser une facture.");
        }
        // Le médiateur manquant ne bloque pas l'émission : l'atelier est prévenu dans « À traiter ».
        String number = invoice.getType() == InvoiceType.CREDIT_NOTE
                ? generateCreditNoteNumber(garageId)
                : generateInvoiceNumber(garageId);
        invoice.setInvoiceNumber(number);
        LocalDate today = LocalDate.now();
        invoice.setIssueDate(today);
        if (invoice.getDueDate() == null) {
            invoice.setDueDate(today.plusDays(30));
        }
        invoice.setStatus(InvoiceStatus.ISSUED);
        Invoice saved = invoiceRepository.save(invoice);
        cashJournalService.recordInvoice(saved);
        log.info("[FACTURE] Émise {} garage={}", saved.getInvoiceNumber(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_ISSUED, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("%s %s émise le %s (%s € TTC), échéance %s — garage=%s",
                        saved.getType() == InvoiceType.CREDIT_NOTE ? "Avoir" : "Facture",
                        saved.getInvoiceNumber(), saved.getIssueDate(), saved.getTotalTtc(),
                        saved.getDueDate(), garageId));
        return saved;
    }

    @Transactional
    public Invoice cancelDraftInvoice(UUID id, UUID garageId) {
        Invoice invoice = getInvoiceById(id, garageId);
        if (invoice.getStatus() != InvoiceStatus.DRAFT) {
            throw new BadRequestException("Seul un brouillon peut être annulé. Pour annuler une facture émise, émettez un avoir.");
        }
        invoice.setStatus(InvoiceStatus.CANCELLED);
        // If this draft is a credit note, break the link so the original invoice can generate a new one
        if (invoice.getType() == InvoiceType.CREDIT_NOTE && invoice.getCreditNoteForInvoice() != null) {
            invoice.setCreditNoteForInvoice(null);
        }
        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Brouillon annulé id={} garage={}", saved.getId(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_CANCELLED, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("Brouillon de facture annulé (%s € TTC) — garage=%s",
                        saved.getTotalTtc(), garageId));
        return saved;
    }

    public Invoice getInvoiceById(UUID id, UUID garageId) {
        return invoiceRepository.findByIdAndGarageId(id, garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", id));
    }

    public Page<Invoice> getInvoices(UUID garageId, Pageable pageable) {
        return invoiceRepository.findByGarageId(garageId, pageable);
    }

    /**
     * Allowed status transitions for {@code PATCH /{id}/status}.
     * Issuing (DRAFT → ISSUED) goes through {@link #issueInvoice} (assigns the legal number);
     * cancelling a draft goes through {@link #cancelDraftInvoice}; an issued invoice can only be
     * reversed by a credit note — never by reverting its status to DRAFT or CANCELLED here.
     * Un règlement change le statut, jamais l'inverse : PAID et PARTIALLY_PAID ne s'atteignent et ne
     * se quittent que par {@link #applyDeposit} ou {@link #cancelPayment}.
     */
    private static final java.util.Map<InvoiceStatus, java.util.Set<InvoiceStatus>> ALLOWED_INVOICE_TRANSITIONS = java.util.Map.of(
            InvoiceStatus.DRAFT, java.util.Set.of(),
            InvoiceStatus.ISSUED, java.util.Set.of(InvoiceStatus.OVERDUE),
            InvoiceStatus.OVERDUE, java.util.Set.of(InvoiceStatus.ISSUED),
            InvoiceStatus.PARTIALLY_PAID, java.util.Set.of(InvoiceStatus.OVERDUE),
            InvoiceStatus.PAID, java.util.Set.of(),
            InvoiceStatus.CANCELLED, java.util.Set.of()
    );

    @Transactional
    public Invoice updateInvoiceStatus(UUID id, UUID garageId, InvoiceStatus status) {
        Invoice invoice = getInvoiceById(id, garageId);
        InvoiceStatus current = invoice.getStatus();
        if (current != status && !ALLOWED_INVOICE_TRANSITIONS.getOrDefault(current, java.util.Set.of()).contains(status)) {
            throw new BadRequestException("Transition de statut interdite : " + current + " → " + status
                    + (current == InvoiceStatus.DRAFT ? " (utilisez « Finaliser la facture »)" : "")
                    + (current == InvoiceStatus.ISSUED && status == InvoiceStatus.CANCELLED ? " (émettez un avoir pour annuler une facture émise)" : "")
                    + (current == InvoiceStatus.PAID || status == InvoiceStatus.PAID || status == InvoiceStatus.PARTIALLY_PAID
                            ? " (enregistrez ou annulez un règlement)" : ""));
        }
        invoice.setStatus(status);
        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Statut {} → {} garage={}", saved.getInvoiceNumber(), status, garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_STATUS, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("Facture %s : %s → %s — garage=%s",
                        saved.getInvoiceNumber(), current, status, garageId));
        return saved;
    }

    public List<Invoice> getClientInvoices(UUID clientId) {
        return invoiceRepository.findByClientId(clientId);
    }

    /** Total déjà encaissé sur une facture, d'après le journal des règlements. */
    public BigDecimal getTotalPaid(UUID invoiceId) {
        return invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateAscCreatedAtAsc(invoiceId).stream()
                .map(InvoicePayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<InvoicePayment> getPayments(UUID invoiceId) {
        return invoicePaymentRepository.findByInvoiceIdOrderByPaymentDateAscCreatedAtAsc(invoiceId);
    }

    /**
     * Enregistre un règlement (acompte ou solde) sur une facture émise.
     *
     * <p>Chaque versement crée une ligne dans {@code invoice_payments} avec sa date et son mode
     * propres. Les champs {@code depositAmount}, {@code paymentDate} et {@code paymentMethod} de la
     * facture restent alimentés — ils ne portent plus la vérité comptable, seulement le cumul et le
     * dernier versement, pour l'affichage et la rétrocompatibilité.
     *
     * @param paymentDate date d'encaissement réelle ; {@code null} = aujourd'hui. Permet de saisir
     *                    a posteriori un chèque reçu la veille sans fausser le récap caisse.
     */
    @Transactional
    public Invoice applyDeposit(UUID id, UUID garageId, BigDecimal depositAmount,
                                String paymentMethod, LocalDate paymentDate) {
        cashJournalService.prepare(garageId);
        Invoice invoice = getInvoiceById(id, garageId);
        if (depositAmount == null || depositAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Le montant du règlement doit être supérieur à 0.");
        }
        if (depositAmount.stripTrailingZeros().scale() > 2) {
            throw new BadRequestException("Le montant du règlement a deux décimales au plus.");
        }
        if (paymentMethod == null || paymentMethod.isBlank()) {
            throw new BadRequestException("Choisissez le mode de règlement.");
        }
        if (invoice.getStatus() != InvoiceStatus.ISSUED
                && invoice.getStatus() != InvoiceStatus.OVERDUE
                && invoice.getStatus() != InvoiceStatus.PARTIALLY_PAID) {
            throw new BadRequestException("Un règlement ne peut être enregistré que sur une facture émise, "
                    + "en retard ou partiellement payée.");
        }
        LocalDate effectiveDate = paymentDate != null ? paymentDate : LocalDate.now();
        if (effectiveDate.isAfter(LocalDate.now())) {
            throw new BadRequestException("La date d'encaissement ne peut pas être dans le futur.");
        }

        BigDecimal existing = getTotalPaid(invoice.getId());
        BigDecimal newTotal = existing.add(depositAmount);
        if (invoice.getTotalTtc() != null && newTotal.compareTo(invoice.getTotalTtc()) > 0) {
            BigDecimal remaining = invoice.getTotalTtc().subtract(existing);
            throw new BadRequestException("Le montant dépasse le reste à payer (" + remaining + " €).");
        }

        PaymentMethod method = PaymentMethod.valueOf(paymentMethod);
        recordPayment(invoice, depositAmount, effectiveDate, method);

        invoice.setDepositAmount(newTotal);
        invoice.setPaymentMethod(method);
        invoice.setPaymentDate(effectiveDate);
        if (invoice.getTotalTtc() != null && newTotal.compareTo(invoice.getTotalTtc()) >= 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        } else {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
        }

        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Règlement {} € le {} ({}) → {} cumul={} € status={} garage={}",
                depositAmount, effectiveDate, method, saved.getInvoiceNumber(), newTotal,
                saved.getStatus(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_PAYMENT, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("Règlement de %s € (%s) encaissé le %s sur la facture %s — cumul %s € sur %s €, statut %s — garage=%s",
                        depositAmount, method, effectiveDate, saved.getInvoiceNumber(),
                        newTotal, saved.getTotalTtc(), saved.getStatus(), garageId));
        return saved;
    }

    private void recordPayment(Invoice invoice, BigDecimal amount, LocalDate date, PaymentMethod method) {
        cashJournalService.recordPayment(invoicePaymentRepository.save(InvoicePayment.builder()
                .invoice(invoice)
                .amount(amount)
                .paymentDate(date)
                .paymentMethod(method)
                .build()));
    }

    /**
     * Annule un règlement saisi par erreur (mauvais montant, mauvais mode, mauvaise facture). Il reste
     * enregistré : un règlement inverse, daté du jour, le compense et porte le motif. Ce n'est pas un
     * remboursement au client, qui passe par un avoir.
     */
    @Transactional
    public Invoice cancelPayment(UUID id, UUID paymentId, UUID garageId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Indiquez pourquoi ce règlement est annulé.");
        }
        cashJournalService.prepare(garageId);
        Invoice invoice = getInvoiceById(id, garageId);
        InvoicePayment original = invoicePaymentRepository.findById(paymentId)
                .filter(p -> p.getInvoice().getId().equals(invoice.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("InvoicePayment", "id", paymentId));
        if (original.getReversalOf() != null) {
            throw new BadRequestException("Cette ligne est déjà une annulation : enregistrez un nouveau règlement.");
        }
        if (invoicePaymentRepository.existsByReversalOfId(paymentId)) {
            throw new ConflictException("Ce règlement est déjà annulé.");
        }
        String trimmed = reason.strip();
        LocalDate today = LocalDate.now();
        cashJournalService.recordPayment(invoicePaymentRepository.save(InvoicePayment.builder()
                .invoice(invoice)
                .amount(original.getAmount().negate())
                .paymentDate(today)
                .paymentMethod(original.getPaymentMethod())
                .note(trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed)
                .reversalOf(original)
                .build()));

        List<InvoicePayment> ledger = getPayments(invoice.getId());
        java.util.Set<UUID> cancelled = ledger.stream().filter(p -> p.getReversalOf() != null)
                .map(p -> p.getReversalOf().getId()).collect(Collectors.toSet());
        InvoicePayment last = ledger.stream()
                .filter(p -> p.getReversalOf() == null && !cancelled.contains(p.getId()))
                .reduce((first, second) -> second).orElse(null);
        BigDecimal paid = getTotalPaid(invoice.getId());
        invoice.setDepositAmount(last != null ? paid : null);
        invoice.setPaymentDate(last != null ? last.getPaymentDate() : null);
        invoice.setPaymentMethod(last != null ? last.getPaymentMethod() : null);
        if (last != null) {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
        } else {
            boolean overdue = invoice.getDueDate() != null && invoice.getDueDate().isBefore(today);
            invoice.setStatus(overdue ? InvoiceStatus.OVERDUE : InvoiceStatus.ISSUED);
        }
        Invoice saved = invoiceRepository.save(invoice);
        log.info("[FACTURE] Règlement {} annulé sur {} garage={}", paymentId, saved.getInvoiceNumber(), garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_PAYMENT_CANCELLED, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("Règlement de %s € (%s) du %s annulé sur la facture %s : %s — garage=%s",
                        original.getAmount(), original.getPaymentMethod(), original.getPaymentDate(),
                        saved.getInvoiceNumber(), trimmed, garageId));
        return saved;
    }

    /**
     * Solde une facture d'un coup (bouton « Marquer payée »).
     *
     * <p>Enregistre le reste à payer comme un règlement, pour que la facture apparaisse au récap
     * caisse et au journal de banque du FEC. Sans cela, tout le flux « marquer payée » — le plus
     * courant — restait invisible de la comptabilité.
     */
    @Transactional
    public Invoice settleInvoice(UUID id, UUID garageId, String paymentMethod, LocalDate paymentDate) {
        Invoice invoice = getInvoiceById(id, garageId);
        InvoiceStatus current = invoice.getStatus();
        if (current == InvoiceStatus.DRAFT || current == InvoiceStatus.CANCELLED) {
            throw new BadRequestException("Transition de statut interdite : " + current + " → PAID"
                    + (current == InvoiceStatus.DRAFT ? " (utilisez « Finaliser la facture »)" : ""));
        }
        BigDecimal remaining = (invoice.getTotalTtc() != null ? invoice.getTotalTtc() : BigDecimal.ZERO)
                .subtract(getTotalPaid(invoice.getId()));
        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            return applyDeposit(id, garageId, remaining, paymentMethod, paymentDate);
        }
        // Déjà intégralement réglée : on aligne seulement le statut.
        InvoiceStatus previous = invoice.getStatus();
        invoice.setStatus(InvoiceStatus.PAID);
        Invoice saved = invoiceRepository.save(invoice);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_STATUS, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("Facture %s marquée payée sans nouveau règlement (déjà soldée) : %s → PAID — garage=%s",
                        saved.getInvoiceNumber(), previous, garageId));
        return saved;
    }

    @Transactional
    public Invoice createCreditNote(UUID invoiceId, UUID garageId,
                                    com.monpetitatelier.dto.request.CreditNoteRequest req) {
        Invoice original = getInvoiceById(invoiceId, garageId);

        if (original.getStatus() == InvoiceStatus.DRAFT || original.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BadRequestException("Un avoir ne peut être créé que pour une facture émise ou payée.");
        }
        if (original.getType() == InvoiceType.CREDIT_NOTE) {
            throw new BadRequestException("Impossible d'émettre un avoir sur un avoir.");
        }
        if (invoiceRepository.existsByCreditNoteForInvoiceId(invoiceId)) {
            throw new BadRequestException("Un avoir existe déjà pour cette facture.");
        }

        String mode = (req != null && req.getMode() != null) ? req.getMode() : "FULL";
        String customNotes = (req != null && req.getNotes() != null) ? req.getNotes()
                : "Avoir pour la facture " + original.getInvoiceNumber();

        Invoice creditNote = Invoice.builder()
                .type(InvoiceType.CREDIT_NOTE)
                .creditNoteForInvoice(original)
                .status(InvoiceStatus.DRAFT)
                .issueDate(LocalDate.now())
                .dueDate(LocalDate.now())
                .client(original.getClient())
                .garage(original.getGarage())
                .notes(customNotes)
                .operationCategory(original.getOperationCategory())
                .build();

        List<InvoiceLine> creditLines;

        if ("FREE".equals(mode) && req != null && req.getFreeAmountHt() != null) {
            BigDecimal ht = req.getFreeAmountHt().negate().abs().negate();
            BigDecimal tva = req.getFreeTvaRate() != null ? req.getFreeTvaRate() : BigDecimal.ZERO;
            BigDecimal tvaAmount = ht.abs().multiply(tva).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP).negate();
            BigDecimal ttc = ht.add(tvaAmount);
            creditLines = List.of(InvoiceLine.builder()
                    .description(req.getFreeDescription() != null ? req.getFreeDescription() : "Avoir")
                    .quantity(BigDecimal.ONE.negate())
                    .unitPriceHt(req.getFreeAmountHt())
                    .tvaRate(tva)
                    .totalHt(ht)
                    .totalTtc(ttc)
                    .invoice(creditNote)
                    .build());
            creditNote.setTotalHt(ht);
            creditNote.setTotalTva(tvaAmount);
            creditNote.setTotalTtc(ttc);

        } else if ("PARTIAL".equals(mode) && req != null && req.getLines() != null && !req.getLines().isEmpty()) {
            java.util.Map<java.util.UUID, InvoiceLine> lineById = original.getLines().stream()
                    .collect(Collectors.toMap(l -> l.getId(), l -> l));
            creditLines = req.getLines().stream()
                    .filter(lr -> lr.getOriginalLineId() != null && lineById.containsKey(lr.getOriginalLineId()))
                    .map(lr -> {
                        InvoiceLine orig = lineById.get(lr.getOriginalLineId());
                        BigDecimal qty = lr.getQuantity() != null ? lr.getQuantity().abs() : orig.getQuantity().abs();
                        BigDecimal unitHt = orig.getUnitPriceHt() != null ? orig.getUnitPriceHt() : BigDecimal.ZERO;
                        BigDecimal tva = orig.getTvaRate() != null ? orig.getTvaRate() : BigDecimal.ZERO;
                        BigDecimal totalHt = unitHt.multiply(qty).setScale(2, java.math.RoundingMode.HALF_UP).negate();
                        BigDecimal tvaAmt = totalHt.abs().multiply(tva).divide(BigDecimal.valueOf(100), 2, java.math.RoundingMode.HALF_UP).negate();
                        return InvoiceLine.builder()
                                .description(orig.getDescription())
                                .quantity(qty.negate())
                                .unitPriceHt(unitHt)
                                .tvaRate(tva)
                                .totalHt(totalHt)
                                .totalTtc(totalHt.add(tvaAmt))
                                .invoice(creditNote)
                                .build();
                    })
                    .collect(Collectors.toList());
            BigDecimal totalHt = creditLines.stream().map(InvoiceLine::getTotalHt).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalTtc = creditLines.stream().map(InvoiceLine::getTotalTtc).reduce(BigDecimal.ZERO, BigDecimal::add);
            creditNote.setTotalHt(totalHt);
            creditNote.setTotalTva(totalTtc.subtract(totalHt));
            creditNote.setTotalTtc(totalTtc);

        } else {
            // FULL mode (default)
            creditLines = original.getLines() != null ? original.getLines().stream()
                    .map(line -> InvoiceLine.builder()
                            .description(line.getDescription())
                            .quantity(line.getQuantity().abs().negate())
                            .unitPriceHt(line.getUnitPriceHt())
                            .tvaRate(line.getTvaRate())
                            .totalHt(line.getTotalHt() != null ? line.getTotalHt().negate() : BigDecimal.ZERO)
                            .totalTtc(line.getTotalTtc() != null ? line.getTotalTtc().negate() : BigDecimal.ZERO)
                            .invoice(creditNote)
                            .build())
                    .collect(Collectors.toList()) : List.of();
            creditNote.setTotalHt(original.getTotalHt() != null ? original.getTotalHt().negate() : BigDecimal.ZERO);
            creditNote.setTotalTtc(original.getTotalTtc() != null ? original.getTotalTtc().negate() : BigDecimal.ZERO);
            creditNote.setTotalTva(original.getTotalTva() != null ? original.getTotalTva().negate() : BigDecimal.ZERO);
        }

        creditNote.setLines(creditLines);
        // Number assigned at issue time (POST /{id}/issue or send-email)
        creditNote.setInvoiceNumber(null);
        Invoice saved;
        try {
            // saveAndFlush : déclenche immédiatement l'index unique uq_invoice_credit_note_for,
            // qui garantit « un seul avoir par facture » même sous accès concurrent / multi-instance.
            saved = invoiceRepository.saveAndFlush(creditNote);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new BadRequestException("Un avoir existe déjà pour cette facture.");
        }
        log.info("[AVOIR] Brouillon créé id={} pour facture {} mode={} garage={}", saved.getId(), original.getInvoiceNumber(), mode, garageId);
        auditLogService.logCurrentUser(garageId, AuditAction.CREDIT_NOTE_CREATED, AuditAction.ENTITY_INVOICE,
                saved.getId().toString(),
                String.format("Avoir (brouillon, mode %s, %s € TTC) créé pour la facture %s — garage=%s",
                        mode, saved.getTotalTtc(), original.getInvoiceNumber(), garageId));
        return saved;
    }

    /**
     * Origine d'une facture, pour le journal d'audit : une facture issue d'un devis accepté ou
     * d'un OR clôturé n'engage pas le garage de la même manière qu'une facture saisie au comptoir.
     */
    private static String describeOrigin(Invoice invoice) {
        if (invoice.getType() == InvoiceType.CREDIT_NOTE) {
            return " (avoir)";
        }
        // L'OR prime : une facture issue d'un OR porte aussi le devis qui lui était rattaché,
        // et c'est l'OR qui a produit les lignes facturées.
        if (invoice.getRepairOrder() != null) {
            return invoice.getQuote() != null
                    ? String.format(" depuis l'OR %s (devis %s)",
                            invoice.getRepairOrder().getOrderNumber(), invoice.getQuote().getQuoteNumber())
                    : " depuis l'OR " + invoice.getRepairOrder().getOrderNumber();
        }
        if (invoice.getQuote() != null) {
            return " depuis le devis " + invoice.getQuote().getQuoteNumber();
        }
        if (invoice.getAppointment() != null) {
            return " depuis un rendez-vous";
        }
        return "";
    }

    private String generateInvoiceNumber(UUID garageId) {
        int seq = nextSequenceValue(garageId, "FA");
        return String.format("FA-%s-%04d", LocalDate.now().format(MONTH_FORMAT), seq);
    }

    private String generateCreditNoteNumber(UUID garageId) {
        int seq = nextSequenceValue(garageId, "AV");
        return String.format("AV-%s-%04d", LocalDate.now().format(MONTH_FORMAT), seq);
    }

    /**
     * Atomic per-garage monthly counter using PostgreSQL INSERT … ON CONFLICT DO UPDATE.
     * Safe under concurrent access and across multiple JVM instances.
     */
    private int nextSequenceValue(UUID garageId, String prefix) {
        String yearMonth = LocalDate.now().format(MONTH_FORMAT);
        Number result = (Number) entityManager.createNativeQuery(
                "INSERT INTO invoice_sequences (garage_id, year_month, prefix, next_val) " +
                "VALUES (?1, ?2, ?3, 1) " +
                "ON CONFLICT (garage_id, year_month, prefix) DO UPDATE " +
                "SET next_val = invoice_sequences.next_val + 1 " +
                "RETURNING next_val")
                .setParameter(1, garageId)
                .setParameter(2, yearMonth)
                .setParameter(3, prefix)
                .getSingleResult();
        return result.intValue();
    }
}
