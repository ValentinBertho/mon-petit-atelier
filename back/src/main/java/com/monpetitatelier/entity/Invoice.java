package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.InvoiceStatus;
import com.monpetitatelier.entity.enums.InvoiceType;
import com.monpetitatelier.entity.enums.PaymentMethod;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import lombok.*;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "invoices")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Slf4j
public class Invoice extends BaseEntity {

    /** Optimistic locking guard — prevents lost updates on concurrent deposit/payment writes. */
    @Version
    @Column(name = "version")
    private Long version;

    /** Unique par garage, pas globalement — index invoices_invoice_number_garage_uniq (migration 044). */
    @Column(name = "invoice_number", nullable = true)
    private String invoiceNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status;

    @Column(name = "issue_date", nullable = true)
    private LocalDate issueDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "total_ht", precision = 10, scale = 2)
    private BigDecimal totalHt;

    @Column(name = "total_tva", precision = 10, scale = 2)
    private BigDecimal totalTva;

    @Column(name = "total_ttc", precision = 10, scale = 2)
    private BigDecimal totalTtc;

    @Column(name = "pdf_url")
    private String pdfUrl;

    @Column(length = 2000)
    private String notes;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "payment_date")
    private LocalDate paymentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 20)
    private PaymentMethod paymentMethod;

    @Column(name = "deposit_amount", precision = 10, scale = 2)
    private java.math.BigDecimal depositAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    @Builder.Default
    private InvoiceType type = InvoiceType.INVOICE;

    /** Mention obligatoire de la facturation électronique : biens, services ou les deux. */
    @Enumerated(EnumType.STRING)
    @Column(name = "operation_category", nullable = false, length = 10)
    @Builder.Default
    private com.monpetitatelier.entity.enums.OperationCategory operationCategory =
            com.monpetitatelier.entity.enums.OperationCategory.MIXED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "credit_note_for_invoice_id")
    private Invoice creditNoteForInvoice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repair_order_id")
    private RepairOrder repairOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quote_id")
    private Quote quote;

    /** Rendez-vous facturé directement, sans OR ni devis. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private Appointment appointment;

    // Préchargement par lot : sur une liste paginée, les lignes de tous les documents de la
    // page sont chargées en une requête au lieu d'une par document.
    @BatchSize(size = 50)
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<InvoiceLine> lines = new ArrayList<>();

    @PreRemove
    public void preRemove() {
        if (status == InvoiceStatus.ISSUED || status == InvoiceStatus.PAID
                || status == InvoiceStatus.PARTIALLY_PAID || status == InvoiceStatus.OVERDUE) {
            throw new IllegalStateException(
                    "Cannot delete invoice " + invoiceNumber + " (status=" + status + "). " +
                    "Issued/paid invoices must be retained for 10 years per French accounting law (L123-22 Code de commerce).");
        }
    }
}
