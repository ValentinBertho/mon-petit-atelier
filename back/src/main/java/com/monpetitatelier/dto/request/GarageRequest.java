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

    /** Chaîne vide : retire la photo. */
    private String coverPhotoUrl;

    private String subscriptionPlan;

    private String garageType;

    private BigDecimal defaultTvaRate;

    private List<BigDecimal> allowedTvaRates;

    // TVA intracommunautaire — format UE générique (2 lettres pays + 2 à 13 caractères),
    // pour ne pas bloquer les ateliers/clients hors France. Champ optionnel.
    @Pattern(regexp = "^([A-Za-z]{2}[0-9A-Za-z ]{2,13})?$",
             message = "Le numéro de TVA doit commencer par le code pays (2 lettres), ex : FR12345678901, BE0123456789.")
    private String tvaIntracommunautaire;

    private Boolean vatExempt;

    /** Option pour le paiement de la TVA d'après les débits. */
    private Boolean vatOnDebits;

    /** Accord pour apparaître dans l'annuaire des ateliers. Absent : inchangé. */
    private Boolean directoryListed;

    private String mediatorName;

    private String mediatorUrl;

    private String rcs;

    private String rcsCity;

    private String capitalSocial;

    private String iban;

    private String bic;

    private String certifications;

    private String legalForm;
}
