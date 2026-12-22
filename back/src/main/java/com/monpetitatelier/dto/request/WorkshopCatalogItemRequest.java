package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.ServiceCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class WorkshopCatalogItemRequest {

    @NotBlank
    private String name;

    private String description;

    /** Prix HT. Ignoré si {@link #priceTtc} est renseigné : un seul des deux est saisi, l'autre en découle. */
    @DecimalMin("0")
    private BigDecimal defaultPriceHt;

    @DecimalMin("0")
    private BigDecimal priceTtc;

    @NotNull
    @DecimalMin("0")
    private BigDecimal tvaRate;

    @NotBlank
    @Pattern(regexp = "PART|LABOR|OTHER")
    private String lineType;

    private Boolean active;

    /** Proposée à l'agenda et à la réservation en ligne. Absent : inchangé (ou non, à la création). */
    private Boolean bookable;

    /** Obligatoire pour une ligne réservable. */
    @Min(5)
    @Max(1440)
    private Integer durationMinutes;

    /** Lue seulement avec {@link #bookable}. */
    private ServiceCategory category;
}
