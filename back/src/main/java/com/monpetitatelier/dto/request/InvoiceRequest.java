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

    /** Rendez-vous terminé que cette facture règle, quand il n'y a pas eu d'OR. */
    private UUID appointmentId;

    private LocalDate dueDate;

    private String notes;

    /** Biens, services ou les deux ; MIXED (pièces et main-d'œuvre) si absent. */
    private com.monpetitatelier.entity.enums.OperationCategory operationCategory;

    private PaymentMethod paymentMethod;

    private LocalDate paymentDate;

    @Valid
    private List<InvoiceLineRequest> lines;
}
