package com.monpetitatelier.dto.response;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Un encaissement sur une facture. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {
    private UUID id;
    private BigDecimal amount;
    private LocalDate paymentDate;
    private String paymentMethod;
    private String note;
    /** Vrai pour la ligne qui annule un règlement ; {@code note} porte alors le motif. */
    private boolean reversal;
    /** Vrai pour un règlement annulé. */
    private boolean cancelled;
}
