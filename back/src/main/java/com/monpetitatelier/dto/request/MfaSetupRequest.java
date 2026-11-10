package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class MfaSetupRequest {

    /** Jeton remis par {@code POST /auth/login} après un mot de passe correct. */
    @NotBlank
    private String mfaToken;
}
