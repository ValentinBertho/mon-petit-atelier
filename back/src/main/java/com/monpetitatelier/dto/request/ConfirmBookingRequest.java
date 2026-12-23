package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ConfirmBookingRequest {

    @NotBlank
    private String sessionToken;

    @NotBlank
    private String otpCode;
}
