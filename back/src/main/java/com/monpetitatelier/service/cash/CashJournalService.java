package com.monpetitatelier.service.cash;

import com.fasterxml.jackson.databind.JsonNode;
import com.monpetitatelier.dto.response.CashJournalResponse;
import com.monpetitatelier.entity.CashJournal;
import com.monpetitatelier.entity.CashRecord;
import com.monpetitatelier.entity.Garage;
import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.CashRecordType;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.exception.BadRequestException;
import com.monpetitatelier.exception.ResourceNotFoundException;
import com.monpetitatelier.repository.CashJournalRepository;
import com.monpetitatelier.repository.CashRecordRepository;
import com.monpetitatelier.repository.GarageRepository;
import com.monpetitatelier.repository.InvoicePaymentRepository;
import com.monpetitatelier.repository.InvoiceRepository;
import com.monpetitatelier.service.AuditLogService;
import com.monpetitatelier.util.AuditAction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Journal des encaissements : les quatre conditions de l'article 286, I-3° bis du CGI
 * (inaltérabilité, sécurisation, conservation, archivage) pour la partie « caisse » de l'outil.
 * Voir {@code docs/technique/encaissements.md}.
 *
 * <p>Toute écriture se fait dans la transaction de l'opération elle-même : une facture émise ou un
 * règlement sans sa ligne au journal n'existe pas.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CashJournalService {

    /**
     * Version du module d'encaissement, citée par l'attestation de l'éditeur. À augmenter seulement
     * si une règle de cette classe, du contenu ou des empreintes change : une nouvelle attestation
     * est alors due à chaque atelier.
     */
    public static final String MODULE_VERSION = "1";

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final int MAX_ISSUES = 20;

    private final CashJournalRepository journalRepository;
    private final CashRecordRepository recordRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoicePaymentRepository paymentRepository;
    private final GarageRepository garageRepository;
    private final AuditLogService auditLogService;

    /**
     * Verrouille le journal de l'atelier et l'ouvre au premier usage, en y reprenant les factures et
     * règlements déjà enregistrés. À appeler <em>avant</em> de modifier la facture ou d'ajouter le
     * règlement, sans quoi l'opération en cours serait prise pour de l'existant.
     */
    @Transactional
    public void prepare(UUID garageId) {
        CashJournal journal = lock(garageId);
        if (journal.getLastSequence() > 0) return;

        List<Invoice> invoices = issuedInvoices(garageId);
        List<InvoicePayment> payments = paymentRepository.findAllByGarage(garageId);
        Map<String, Object> opening = new LinkedHashMap<>();
        opening.put("facturesReprises", invoices.size());
        opening.put("reglementsRepris", payments.size());
        append(journal, CashRecordType.OPENING, LocalDate.now(PARIS), null, opening, false);
        invoices.stream()
                .sorted(Comparator.comparing(Invoice::getIssueDate).thenComparing(Invoice::getInvoiceNumber))
                .forEach(invoice -> appendInvoice(journal, invoice, true));
        payments.forEach(payment -> appendPayment(journal, payment, true));
        log.info("[CAISSE] Journal ouvert garage={} : {} facture(s) et {} règlement(s) repris",
                garageId, invoices.size(), payments.size());
    }

    @Transactional
    public void recordInvoice(Invoice invoice) {
        appendInvoice(lock(invoice.getGarage().getId()), invoice, false);
    }

    @Transactional
    public void recordPayment(InvoicePayment payment) {
        appendPayment(lock(payment.getInvoice().getGarage().getId()), payment, false);
    }

    private void appendInvoice(CashJournal journal, Invoice invoice, boolean carriedOver) {
        Map<String, Object> content = CashEntry.ofInvoice(invoice);
        content.put("atelier", invoice.getGarage().getName());
        content.put("siret", invoice.getGarage().getSiret());
        append(journal, invoice.getType() == InvoiceType.CREDIT_NOTE ? CashRecordType.CREDIT_NOTE : CashRecordType.INVOICE,
                invoice.getIssueDate(), invoice.getId(), content, carriedOver);
    }

    private void appendPayment(CashJournal journal, InvoicePayment payment, boolean carriedOver) {
        append(journal, payment.getReversalOf() != null ? CashRecordType.PAYMENT_REVERSAL : CashRecordType.PAYMENT,
                payment.getPaymentDate(), payment.getId(), CashEntry.ofPayment(payment), carriedOver);
    }

    private CashJournal lock(UUID garageId) {
        journalRepository.createIfAbsent(garageId, CashEntry.GENESIS);
        return journalRepository.findForUpdate(garageId)
                .orElseThrow(() -> new IllegalStateException("Journal des encaissements introuvable"));
    }

    private void append(CashJournal journal, CashRecordType type, LocalDate operationDate, UUID sourceId,
                        Map<String, Object> details, boolean carriedOver) {
        Map<String, Object> content = new LinkedHashMap<>();
        content.put("enregistreLe", OffsetDateTime.now(PARIS).truncatedTo(ChronoUnit.SECONDS).toString());
        content.put("operationLe", operationDate.toString());
        if (sourceId != null) content.put("id", sourceId.toString());
        if (carriedOver) content.put("reprise", true);
        content.putAll(details);
        String json = CashEntry.write(content);

        long sequence = journal.getLastSequence() + 1;
        String hash = CashEntry.hash(sequence, type, json, journal.getLastHash());
        recordRepository.save(CashRecord.builder()
                .garageId(journal.getGarageId())
                .sequenceNo(sequence)
                .type(type)
                .operationDate(operationDate)
                .sourceId(sourceId)
                .content(json)
                .previousHash(journal.getLastHash())
                .hash(hash)
                .build());
        journal.setLastSequence(sequence);
        journal.setLastHash(hash);
        journalRepository.save(journal);
    }

    /** Totaux d'une période, contrôle du journal et archives déjà produites. */
    @Transactional
    public CashJournalResponse overview(UUID garageId, LocalDate from, LocalDate to) {
        checkPeriod(from, to);
        prepare(garageId);
        List<CashRecord> records = recordRepository.findByGarageIdOrderBySequenceNoAsc(garageId);
        return CashJournalResponse.builder()
                .from(from)
                .to(to)
                .openedAt(CashEntry.read(records.get(0)).path("enregistreLe").asText())
                .moduleVersion(MODULE_VERSION)
                .records(records.size())
                .period(CashTotals.of(within(records, from, to)))
                .sinceOpening(CashTotals.of(records))
                .issues(verify(garageId, records))
                .archives(records.stream()
                        .filter(r -> r.getType() == CashRecordType.ARCHIVE)
                        .sorted(Comparator.comparingLong(CashRecord::getSequenceNo).reversed())
                        .map(CashJournalService::toArchive)
                        .toList())
                .build();
    }

    /**
     * Fichier d'archive d'une période. Son empreinte est inscrite au journal, qui en garde donc la
     * date et permet de prouver plus tard qu'il n'a pas été retouché.
     */
    @Transactional
    public CashArchive archive(UUID garageId, LocalDate from, LocalDate to) {
        checkPeriod(from, to);
        Garage garage = garageRepository.findById(garageId)
                .orElseThrow(() -> new ResourceNotFoundException("Garage", "id", garageId));
        prepare(garageId);
        CashJournal journal = lock(garageId);
        List<CashRecord> records = recordRepository.findByGarageIdOrderBySequenceNoAsc(garageId);
        List<CashRecord> selected = within(records, from, to);
        CashArchive archive = CashArchiveWriter.write(garage, from, to, selected, records, verify(garageId, records));

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("du", from.toString());
        content.put("au", to.toString());
        content.put("lignes", selected.size());
        content.put("fichier", archive.fileName());
        content.put("sha256", archive.sha256());
        append(journal, CashRecordType.ARCHIVE, LocalDate.now(PARIS), null, content, false);
        auditLogService.logCurrentUser(garageId, AuditAction.INVOICE_CASH_ARCHIVE, AuditAction.ENTITY_INVOICE, null,
                String.format("Archive des encaissements du %s au %s (%d lignes) — garage=%s", from, to, selected.size(), garageId));
        return archive;
    }

    /** Vrai si l'année a des opérations qu'aucune archive ne couvre encore. */
    @Transactional(readOnly = true)
    public boolean needsArchive(UUID garageId, int year) {
        LocalDate start = LocalDate.of(year, 1, 1);
        LocalDate end = LocalDate.of(year, 12, 31);
        Long last = recordRepository.findLastOperation(garageId, start, end);
        if (last == null) return false;
        return recordRepository.findByGarageIdAndTypeOrderBySequenceNoDesc(garageId, CashRecordType.ARCHIVE).stream()
                .filter(archive -> archive.getSequenceNo() > last)
                .map(CashJournalService::toArchive)
                .noneMatch(archive -> !archive.from().isAfter(start) && !archive.to().isBefore(end));
    }

    /**
     * Anomalies du journal, en clair. Vide quand tout concorde : les empreintes s'enchaînent, aucune
     * ligne ne manque, et chaque facture et règlement en base est bien celui qui a été écrit.
     */
    private List<String> verify(UUID garageId, List<CashRecord> records) {
        List<String> issues = new ArrayList<>();
        String previous = CashEntry.GENESIS;
        long expected = 1;
        for (CashRecord record : records) {
            if (record.getSequenceNo() != expected) {
                issues.add("Ligne " + expected + " absente du journal.");
            } else if (!record.getPreviousHash().equals(previous)
                    || !CashEntry.hash(record.getSequenceNo(), record.getType(), record.getContent(), previous).equals(record.getHash())
                    || !record.getOperationDate().toString().equals(CashEntry.read(record).path("operationLe").asText())) {
                issues.add("Ligne " + record.getSequenceNo() + " du journal modifiée après son enregistrement.");
            }
            previous = record.getHash();
            expected = record.getSequenceNo() + 1;
        }
        CashJournal journal = journalRepository.findById(garageId).orElse(null);
        if (journal == null || journal.getLastSequence() != expected - 1 || !journal.getLastHash().equals(previous)) {
            issues.add("Des lignes manquent à la fin du journal.");
        }

        Map<UUID, CashRecord> sales = bySource(records, CashRecordType::isSale);
        for (Invoice invoice : issuedInvoices(garageId)) {
            compare(sales.remove(invoice.getId()), CashEntry.ofInvoice(invoice), "Facture " + invoice.getInvoiceNumber(), issues);
        }
        sales.values().forEach(r -> issues.add("Facture " + CashEntry.read(r).path("numero").asText() + " supprimée de la base."));

        Map<UUID, CashRecord> payments = bySource(records, CashRecordType::isPayment);
        for (InvoicePayment payment : paymentRepository.findAllByGarage(garageId)) {
            compare(payments.remove(payment.getId()), CashEntry.ofPayment(payment),
                    "Règlement de " + CashEntry.amount(payment.getAmount()) + " € sur " + payment.getInvoice().getInvoiceNumber(), issues);
        }
        payments.values().forEach(r -> issues.add("Règlement de " + CashEntry.read(r).path("montant").asText()
                + " € sur " + CashEntry.read(r).path("facture").asText() + " supprimé de la base."));

        if (!issues.isEmpty()) {
            log.error("[CAISSE] Journal des encaissements en anomalie garage={} : {}", garageId, issues.size());
        }
        return issues.size() > MAX_ISSUES ? List.copyOf(issues.subList(0, MAX_ISSUES)) : issues;
    }

    private static void compare(CashRecord record, Map<String, Object> current, String label, List<String> issues) {
        if (record == null) {
            issues.add(label + " absent du journal.");
        } else if (!CashEntry.matches(record, current)) {
            issues.add(label + " différent de ce qui a été enregistré.");
        }
    }

    private static Map<UUID, CashRecord> bySource(List<CashRecord> records, java.util.function.Predicate<CashRecordType> types) {
        return records.stream().filter(r -> types.test(r.getType()) && r.getSourceId() != null)
                .collect(Collectors.toMap(CashRecord::getSourceId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
    }

    private List<Invoice> issuedInvoices(UUID garageId) {
        return invoiceRepository.findByGarageId(garageId).stream()
                .filter(invoice -> invoice.getInvoiceNumber() != null && invoice.getIssueDate() != null)
                .toList();
    }

    private static List<CashRecord> within(List<CashRecord> records, LocalDate from, LocalDate to) {
        return records.stream()
                .filter(r -> r.getType().isSale() || r.getType().isPayment())
                .filter(r -> !r.getOperationDate().isBefore(from) && !r.getOperationDate().isAfter(to))
                .toList();
    }

    private static CashJournalResponse.Archive toArchive(CashRecord record) {
        JsonNode content = CashEntry.read(record);
        return new CashJournalResponse.Archive(content.path("enregistreLe").asText(),
                LocalDate.parse(content.path("du").asText()), LocalDate.parse(content.path("au").asText()),
                content.path("lignes").asInt(), content.path("fichier").asText(), content.path("sha256").asText());
    }

    private static void checkPeriod(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new BadRequestException("La date de début doit précéder la date de fin.");
    }
}
