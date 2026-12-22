package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceResponse {

    private UUID id;

    private String invoiceNumber;

    private String status;

    private LocalDate issueDate;

    private LocalDate dueDate;

    private BigDecimal totalHt;

    private BigDecimal totalTva;

    private BigDecimal totalTtc;

    private String notes;

    private String operationCategory;

    private String clientFullName;

    private UUID clientId;

    private String vehicleInfo;

    private UUID repairOrderId;

    private String repairOrderNumber;

    private UUID quoteId;

    private UUID appointmentId;

    private String quoteNumber;

    private BigDecimal depositAmount;

    private LocalDate paymentDate;

    private String paymentMethod;

    /** Détail des encaissements (date, montant, mode) — une facture peut être réglée en plusieurs fois. */
    private List<PaymentResponse> payments;

    /** Reste à payer = TTC − somme des règlements. */
    private BigDecimal remainingAmount;

    private List<InvoiceLineResponse> lines;

    private LocalDateTime createdAt;

    /** Rempli seulement en réponse à un envoi. */
    private EmailDelivery emailDelivery;

    private String type;

    private UUID creditNoteForInvoiceId;
    private String creditNoteForInvoiceNumber;

    private UUID creditNoteId;
    private String creditNoteNumber;
}
