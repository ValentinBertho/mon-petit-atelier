package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GarageRequest {

    @NotBlank
    private String name;

    private String siret;

    private String addressLine1;

    private String addressLine2;

    private String zipCode;

    private String city;

    private String phone;

    private String email;

    private String description;

    private String logoUrl;

    private String subscriptionPlan;

    private String garageType;

    private BigDecimal defaultTvaRate;

    private List<BigDecimal> allowedTvaRates;

    @Pattern(regexp = "^(FR[0-9A-Z]{2}[0-9]{9})?$",
             message = "Le numéro de TVA intracommunautaire doit être au format FR + 2 caractères + 9 chiffres SIREN (ex: FR12345678901)")
    private String tvaIntracommunautaire;

    private String rcs;

    private String rcsCity;

    private String capitalSocial;

    private String iban;

    private String bic;

    private String certifications;

    private String legalForm;
}
