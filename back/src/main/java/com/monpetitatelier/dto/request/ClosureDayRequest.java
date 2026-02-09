package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ClosureDayRequest {

    @NotNull
    private LocalDate closureDate;

    private String reason;
}
