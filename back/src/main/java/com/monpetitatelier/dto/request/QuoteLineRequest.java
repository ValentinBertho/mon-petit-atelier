package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class QuoteLineRequest {

    @NotBlank
    private String description;

    @NotNull
    private Integer quantity;

    @NotNull
    private BigDecimal unitPriceHt;

    @NotNull
    private BigDecimal tvaRate;

    private String lineType; // PART, LABOR, OTHER
}
