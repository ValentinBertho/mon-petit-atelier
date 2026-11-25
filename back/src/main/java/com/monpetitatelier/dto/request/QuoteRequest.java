package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
public class QuoteRequest {

    @NotNull
    private UUID clientId;

    private UUID vehicleId;

    private LocalDate validUntil;

    private String notes;

    @jakarta.validation.Valid
    private List<QuoteLineRequest> lines;
}
