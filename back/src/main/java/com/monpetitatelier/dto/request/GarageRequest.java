package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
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

    private String tvaIntracommunautaire;

    private String rcs;

    private String rcsCity;

    private String capitalSocial;

    private String iban;

    private String bic;

    private String certifications;
}
