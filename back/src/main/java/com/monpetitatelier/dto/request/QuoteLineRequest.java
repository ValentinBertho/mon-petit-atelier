package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class QuoteLineRequest {

    @NotBlank
    private String description;

    @NotNull
    @Digits(integer = 8, fraction = 2, message = "Deux décimales au plus (ex. 1,5 h)")
    private BigDecimal quantity;

    @NotNull
    private BigDecimal unitPriceHt;

    private BigDecimal tvaRate;

    private String lineType; // PART, LABOR, OTHER
}
