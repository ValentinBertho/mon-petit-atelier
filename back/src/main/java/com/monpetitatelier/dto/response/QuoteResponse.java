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
public class QuoteResponse {

    private UUID id;

    private String quoteNumber;

    private String status;

    private LocalDate validUntil;

    private BigDecimal totalHt;

    private BigDecimal totalTva;

    private BigDecimal totalTtc;

    private String notes;

    private String clientSignatureUrl;


    private UUID clientId;

    private String clientFullName;

    private String clientPhone;

    private String clientEmail;

    /** Rempli seulement en réponse à un envoi. */
    private EmailDelivery emailDelivery;

    private UUID vehicleId;

    private String vehicleInfo;

    private String repairOrderNumber;

    private UUID repairOrderId;

    private String linkedInvoiceNumber;

    /** Date de la signature du client. */
    private java.time.LocalDateTime signedAt;

    private UUID appointmentId;

    private boolean complementary;

    private java.time.LocalDateTime linesAddedToOrderAt;

    private boolean requestedByClient;

    private String clientRequestMessage;

    private String refusalReason;

    /** Devis que celui-ci remplace. */
    private UUID revisionOfId;

    private String revisionOfNumber;

    /** Révision qui a remplacé ce devis. */
    private UUID revisedById;

    private String revisedByNumber;

    private UUID linkedInvoiceId;

    private List<QuoteLineResponse> lines;

    private LocalDateTime createdAt;
}
