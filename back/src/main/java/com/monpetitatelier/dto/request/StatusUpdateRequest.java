package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class StatusUpdateRequest {
    private String clientSignatureDataUrl;

    /** Raison du refus d'un devis, facultative, donnée par le client. */
    private String refusalReason;
}
