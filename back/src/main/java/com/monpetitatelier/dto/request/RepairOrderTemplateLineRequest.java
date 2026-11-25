package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepairOrderTemplateLineRequest {

    @NotBlank
    private String description;

    @NotNull
    @DecimalMin(value = "0.01", message = "La quantité doit être positive")
    @Digits(integer = 8, fraction = 2, message = "Deux décimales au plus (ex. 1,5 h)")
    private BigDecimal quantity;

    @NotNull
    private BigDecimal unitPrice;

    private BigDecimal tvaRate;

    private String lineType = "PART";
}
