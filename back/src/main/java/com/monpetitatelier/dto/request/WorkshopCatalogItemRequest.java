package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkshopCatalogItemRequest {

    @NotBlank
    private String name;

    private String description;

    @NotNull
    private BigDecimal defaultPriceHt;

    @NotNull
    private BigDecimal tvaRate;

    @NotBlank
    private String lineType;

    private Boolean active;
}
