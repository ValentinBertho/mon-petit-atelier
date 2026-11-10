package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MfaVerifyRequest {

    @NotBlank
    private String mfaToken;

    /** Code à 6 chiffres affiché par l'application d'authentification. */
    @NotBlank
    private String code;
}
