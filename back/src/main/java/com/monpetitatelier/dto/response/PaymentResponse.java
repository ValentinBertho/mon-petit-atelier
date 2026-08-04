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
}
