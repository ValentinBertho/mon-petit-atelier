package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class InvoiceLineRequest {

    @NotBlank
    private String description;

    @NotNull
    @Digits(integer = 8, fraction = 2, message = "Deux décimales au plus (ex. 1,5 h)")
    private BigDecimal quantity;

    @NotNull
    private BigDecimal unitPriceHt;

    @NotNull
    private BigDecimal tvaRate;

    private String lineType;
}
