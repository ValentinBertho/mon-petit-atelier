package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvoiceRequest {

    @NotNull
    private UUID clientId;

    private UUID vehicleId;

    private UUID repairOrderId;

    private UUID quoteId;

    private LocalDate dueDate;

    private String notes;

    private PaymentMethod paymentMethod;

    private LocalDate paymentDate;

    @Valid
    private List<InvoiceLineRequest> lines;
}
