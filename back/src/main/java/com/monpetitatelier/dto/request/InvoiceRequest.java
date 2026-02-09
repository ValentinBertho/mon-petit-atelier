package com.monpetitatelier.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
public class InvoiceRequest {

    @NotNull
    private UUID clientId;

    private UUID vehicleId;

    private UUID repairOrderId;

    private UUID quoteId;

    private LocalDate dueDate;

    private String notes;

    @Valid
    private List<InvoiceLineRequest> lines;
}
