package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.FacadeBuilding;
import com.monpetitatelier.entity.enums.FacadeSign;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class FacadeRequest {

    private static final String COLOR = "#[0-9A-Fa-f]{6}";

    @NotNull
    private FacadeBuilding building;

    @NotNull
    private FacadeSign sign;

    @NotNull @Min(1) @Max(3)
    private Integer bays;

    @NotNull @Pattern(regexp = COLOR)
    private String accent;

    @NotNull @Pattern(regexp = COLOR)
    private String wall;

    @NotNull @Pattern(regexp = COLOR)
    private String door;

    @Size(max = 40, message = "Le texte de l'enseigne est limité à 40 caractères.")
    private String signText;
}
