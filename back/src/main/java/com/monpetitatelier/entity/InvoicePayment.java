package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Un règlement encaissé sur une facture.
 *
 * <p>Une facture peut être réglée en plusieurs fois (acompte à la commande, solde à la
 * restitution). Chaque versement conserve son montant, sa date et son mode : c'est ce qui permet
 * au récap caisse de refléter le tiroir réel et à l'export FEC de dater correctement les écritures
 * du journal de banque.
 */
@Entity
@Table(name = "invoice_payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoicePayment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(name = "amount", precision = 10, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    /** Peut être nul sur les règlements repris par la migration 056 (mode inconnu à l'époque). */
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 20)
    private PaymentMethod paymentMethod;

    /** Motif de l'annulation, pour un règlement inverse. */
    @Column(name = "note", length = 255)
    private String note;

    /**
     * Règlement annulé par celui-ci, dont le montant est l'opposé. Un règlement ne se modifie et ne
     * s'efface jamais : la base elle-même le refuse (migration 088).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reversal_of_id")
    private InvoicePayment reversalOf;
}
