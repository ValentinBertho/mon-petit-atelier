package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ConfirmBookingRequest {

    @NotBlank
    private String sessionToken;

    @NotBlank
    private String otpCode;
}
