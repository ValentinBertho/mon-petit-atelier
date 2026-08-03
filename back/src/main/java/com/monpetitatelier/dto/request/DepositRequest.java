package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class DepositRequest {
    private BigDecimal depositAmount;
    private String paymentMethod;
    /** Date d'encaissement réelle. Null = aujourd'hui. Permet de saisir un règlement a posteriori. */
    private LocalDate paymentDate;
}
