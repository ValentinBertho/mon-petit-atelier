package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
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

    private Integer mileageAtEntry;

    private Integer mileageAtExit;

    private java.time.LocalDate nextMotDate;

    private java.time.LocalDate nextServiceDate;

    @jakarta.validation.Valid
    private List<RepairOrderLineRequest> lines;
}
