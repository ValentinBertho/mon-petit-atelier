package com.monpetitatelier.service;

import com.monpetitatelier.entity.Invoice;
import com.monpetitatelier.entity.InvoicePayment;
import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Slf4j
public class FecExportService {

    private final InvoiceRepository invoiceRepository;
    private final com.monpetitatelier.repository.InvoicePaymentRepository invoicePaymentRepository;

    private static final DateTimeFormatter FEC_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String HEADER = "JournalCode|JournalLib|EcritureNum|EcritureDate|CompteNum|CompteLib|CompAuxNum|CompAuxLib|PieceRef|PieceDate|EcritureLib|Debit|Credit|EcritureLet|DateLet|ValidDate|Montantdevise|Idevise";

    @Transactional(readOnly = true)
    public String generateFec(UUID garageId, LocalDate startDate, LocalDate endDate) {
        List<Invoice> invoices = invoiceRepository.findByGarageId(garageId).stream()
                .filter(inv -> inv.getStatus() == InvoiceStatus.ISSUED
                        || inv.getStatus() == InvoiceStatus.PAID
                        || inv.getStatus() == InvoiceStatus.PARTIALLY_PAID
                        || inv.getStatus() == InvoiceStatus.OVERDUE)
                .filter(inv -> inv.getIssueDate() != null)
                .filter(inv -> !inv.getIssueDate().isBefore(startDate) && !inv.getIssueDate().isAfter(endDate))
                .sorted((a, b) -> a.getIssueDate().compareTo(b.getIssueDate()))
                .toList();

        StringBuilder sb = new StringBuilder();
        sb.append(HEADER).append('\n');

        AtomicInteger veSeq = new AtomicInteger(0);
        AtomicInteger bqSeq = new AtomicInteger(0);

        for (Invoice inv : invoices) {
            boolean isCreditNote = inv.getType() == InvoiceType.CREDIT_NOTE;
            String ecritureNum = "VE-" + String.format("%04d", veSeq.incrementAndGet());
            String ecritureDate = inv.getIssueDate().format(FEC_DATE_FMT);
            String pieceRef = inv.getInvoiceNumber() != null ? inv.getInvoiceNumber() : "";
            String pieceDate = ecritureDate;
            String validDate = ecritureDate;

            String clientName = "";
            String clientRef = "";
            if (inv.getClient() != null) {
                clientName = (inv.getClient().getFirstName() != null ? inv.getClient().getFirstName() : "")
                        + " " + (inv.getClient().getLastName() != null ? inv.getClient().getLastName() : "");
                clientName = clientName.trim();
                clientRef = "C" + inv.getClient().getId().toString().substring(0, 8).toUpperCase();
            }

            BigDecimal totalTtc = inv.getTotalTtc() != null ? inv.getTotalTtc().abs() : BigDecimal.ZERO;
            BigDecimal totalHt = inv.getTotalHt() != null ? inv.getTotalHt().abs() : BigDecimal.ZERO;
            BigDecimal totalTva = inv.getTotalTva() != null ? inv.getTotalTva().abs() : BigDecimal.ZERO;

            String label = isCreditNote ? "Avoir " + pieceRef : "Facture " + pieceRef;

            if (!isCreditNote) {
                // Debit 411000 (Clients) for TTC
                sb.append(fecLine("VE", "Journal des ventes", ecritureNum, ecritureDate,
                        "411000", "Clients", clientRef, clientName,
                        pieceRef, pieceDate, label,
                        formatAmount(totalTtc), formatAmount(BigDecimal.ZERO),
                        "", "", validDate, "", "")).append('\n');

                // Credit 706000 (Prestations de services) for HT
                sb.append(fecLine("VE", "Journal des ventes", ecritureNum, ecritureDate,
                        "706000", "Prestations de services", "", "",
                        pieceRef, pieceDate, label,
                        formatAmount(BigDecimal.ZERO), formatAmount(totalHt),
                        "", "", validDate, "", "")).append('\n');

                // Credit 445710 (TVA collectee) for TVA
                if (totalTva.compareTo(BigDecimal.ZERO) > 0) {
                    sb.append(fecLine("VE", "Journal des ventes", ecritureNum, ecritureDate,
                            "445710", "TVA collectee", "", "",
                            pieceRef, pieceDate, label,
                            formatAmount(BigDecimal.ZERO), formatAmount(totalTva),
                            "", "", validDate, "", "")).append('\n');
                }
            } else {
                // Credit note: reverse entries
                // Credit 411000 (Clients) for TTC
                sb.append(fecLine("VE", "Journal des ventes", ecritureNum, ecritureDate,
                        "411000", "Clients", clientRef, clientName,
                        pieceRef, pieceDate, label,
                        formatAmount(BigDecimal.ZERO), formatAmount(totalTtc),
                        "", "", validDate, "", "")).append('\n');

                // Debit 706000 (Prestations de services) for HT
                sb.append(fecLine("VE", "Journal des ventes", ecritureNum, ecritureDate,
                        "706000", "Prestations de services", "", "",
                        pieceRef, pieceDate, label,
                        formatAmount(totalHt), formatAmount(BigDecimal.ZERO),
                        "", "", validDate, "", "")).append('\n');

                // Debit 445710 (TVA collectee) for TVA
                if (totalTva.compareTo(BigDecimal.ZERO) > 0) {
                    sb.append(fecLine("VE", "Journal des ventes", ecritureNum, ecritureDate,
                            "445710", "TVA collectee", "", "",
                            pieceRef, pieceDate, label,
                            formatAmount(totalTva), formatAmount(BigDecimal.ZERO),
                            "", "", validDate, "", "")).append('\n');
                }
            }
        }

        // ── Journal de banque ─────────────────────────────────────────────────────────────────
        // Une écriture par règlement réellement encaissé dans la période, à sa date et pour son
        // montant propre. L'ancienne version ne produisait une écriture que si la facture était
        // intégralement PAID, et y passait le TTC entier à la date du dernier versement : un
        // acompte encaissé en janvier puis soldé en mars n'apparaissait pas en janvier et
        // remontait pour la totalité en mars. Une facture restée partiellement payée en fin
        // d'exercice n'avait, elle, aucune contrepartie bancaire.
        List<InvoicePayment> payments = invoicePaymentRepository
                .findByGarageAndPeriod(garageId, startDate, endDate);

        for (InvoicePayment payment : payments) {
            Invoice inv = payment.getInvoice();
            boolean isCreditNote = inv.getType() == InvoiceType.CREDIT_NOTE;
            String bqNum = "BQ-" + String.format("%04d", bqSeq.incrementAndGet());
            String payDate = payment.getPaymentDate().format(FEC_DATE_FMT);
            String pieceRef = inv.getInvoiceNumber() != null ? inv.getInvoiceNumber() : "";
            String payLabel = (payment.getReversalOf() != null ? "Annulation reglement " : "Reglement ") + pieceRef;
            BigDecimal amount = payment.getAmount() != null ? payment.getAmount().abs() : BigDecimal.ZERO;

            String clientName = "";
            String clientRef = "";
            if (inv.getClient() != null) {
                clientName = ((inv.getClient().getFirstName() != null ? inv.getClient().getFirstName() : "")
                        + " " + (inv.getClient().getLastName() != null ? inv.getClient().getLastName() : "")).trim();
                clientRef = "C" + inv.getClient().getId().toString().substring(0, 8).toUpperCase();
            }

            // Encaissement : banque au débit, client au crédit. Le remboursement d'un avoir inverse,
            // de même que l'annulation d'un règlement saisi par erreur (montant négatif).
            boolean outgoing = isCreditNote || (payment.getAmount() != null && payment.getAmount().signum() < 0);
            BigDecimal bankDebit = outgoing ? BigDecimal.ZERO : amount;
            BigDecimal bankCredit = outgoing ? amount : BigDecimal.ZERO;

            sb.append(fecLine("BQ", "Journal de banque", bqNum, payDate,
                    "512000", "Banque", "", "",
                    pieceRef, payDate, payLabel,
                    formatAmount(bankDebit), formatAmount(bankCredit),
                    "", "", payDate, "", "")).append('\n');

            sb.append(fecLine("BQ", "Journal de banque", bqNum, payDate,
                    "411000", "Clients", clientRef, clientName,
                    pieceRef, payDate, payLabel,
                    formatAmount(bankCredit), formatAmount(bankDebit),
                    "", "", payDate, "", "")).append('\n');
        }

        log.info("[FEC] Export garage={} periode={} a {} — {} facture(s), {} reglement(s)",
                garageId, startDate, endDate, invoices.size(), payments.size());
        return sb.toString();
    }

    private String fecLine(String journalCode, String journalLib, String ecritureNum,
                           String ecritureDate, String compteNum, String compteLib,
                           String compAuxNum, String compAuxLib, String pieceRef,
                           String pieceDate, String ecritureLib, String debit, String credit,
                           String ecritureLet, String dateLet, String validDate,
                           String montantDevise, String iDevise) {
        return String.join("|",
                journalCode, journalLib, ecritureNum, ecritureDate,
                compteNum, compteLib, compAuxNum, compAuxLib,
                pieceRef, pieceDate, ecritureLib,
                debit, credit, ecritureLet, dateLet, validDate,
                montantDevise, iDevise);
    }

    /**
     * Format amount in French decimal format: comma as separator, no thousands separator.
     * e.g. 1234.56 → "1234,56"
     */
    private String formatAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) == 0) {
            return "0,00";
        }
        String formatted = amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        return formatted.replace('.', ',');
    }
}
