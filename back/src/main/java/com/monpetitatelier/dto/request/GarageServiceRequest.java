package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class GarageServiceRequest {

    @NotBlank
    private String name;

    private String description;

    @NotNull
    private Integer durationMinutes;

    private BigDecimal estimatedPrice;

    private Boolean active;
}
