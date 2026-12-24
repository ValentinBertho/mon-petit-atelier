package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GarageResponse {

    private UUID id;

    private String name;

    private String siret;

    private String addressLine1;

    private String addressLine2;

    private String zipCode;

    private String city;

    private String phone;

    private String email;

    private String description;

    private String slug;

    private String logoUrl;
    private String coverPhotoUrl;
    /** Absente : façade proposée par le site. */
    private FacadeResponse facade;

    private boolean active;

    private String subscriptionPlan;

    private BigDecimal defaultTvaRate;

    private List<BigDecimal> allowedTvaRates;

    private String tvaIntracommunautaire;

    private Boolean vatExempt;

    private Boolean vatOnDebits;

    private String mediatorName;

    private String mediatorUrl;

    private String rcs;

    private String rcsCity;

    private String capitalSocial;

    private LocalDateTime createdAt;

    private boolean onboardingCompleted;

    private String iban;

    private String bic;

    private String certifications;

    private String legalForm;

    private List<String> activeModules;

    /** AUTO, MOTO, CYCLE ou MULTI : libellés, prestations proposées et inspection en dépendent. */
    private String garageType;

    private boolean directoryListed;

    private LocalDateTime directoryListedAt;

    /** Adresse localisée sur la carte. */
    private boolean located;

    /** Dernière tentative de localisation : avec {@code located = false}, l'adresse est introuvable. */
    private LocalDateTime geocodedAt;
}
