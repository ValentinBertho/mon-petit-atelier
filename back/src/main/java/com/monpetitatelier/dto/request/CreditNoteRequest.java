package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreditNoteRequest {

    /** "FULL" (default), "PARTIAL" or "FREE" */
    private String mode;

    /** For mode=FREE: a description for the single avoir line */
    private String freeDescription;

    /** For mode=FREE: the amount HT of the avoir */
    private BigDecimal freeAmountHt;

    /** For mode=FREE: the TVA rate to apply */
    private BigDecimal freeTvaRate;

    /** For mode=PARTIAL: list of selected lines with optional quantity override */
    private List<CreditNoteLineRequest> lines;

    private String notes;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CreditNoteLineRequest {
        /** ID of the original invoice line to credit */
        private UUID originalLineId;
        /** Quantity to credit (defaults to original quantity if null) */
        private BigDecimal quantity;
    }
}
