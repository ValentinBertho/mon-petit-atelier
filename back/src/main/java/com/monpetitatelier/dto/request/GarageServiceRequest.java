package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.ServiceCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GarageServiceRequest {

    @NotBlank
    private String name;

    private String description;

    @NotNull
    private Integer durationMinutes;

    private BigDecimal estimatedPrice;

    private Boolean active;

    /** Facultative. Une valeur hors de la liste est refusée en 400. */
    private ServiceCategory category;
}
