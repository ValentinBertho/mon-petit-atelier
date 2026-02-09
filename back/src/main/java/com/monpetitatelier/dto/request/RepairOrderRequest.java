package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
public class RepairOrderRequest {

    private String description;

    private String notes;

    @NotNull
    private UUID clientId;

    @NotNull
    private UUID vehicleId;

    private UUID mechanicId;

    private UUID appointmentId;

    private BigDecimal laborHours;

    private BigDecimal hourlyRate;

    private List<RepairOrderLineRequest> lines;
}
