package com.monpetitatelier.dto.response;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Récapitulatif de caisse d'une journée : encaissements (factures payées ce jour-là)
 * regroupés par mode de paiement.
 */
@Data
@Builder
public class CashClosingResponse {

    private LocalDate date;
    private BigDecimal total;
    private int count;
    private List<Line> byMethod;

    @Data
    @Builder
    public static class Line {
        private String method;   // CB, VIREMENT, ESPECES, CHEQUE, AUTRE
        private String label;    // libellé français
        private BigDecimal amount;
        private int count;
    }
}
