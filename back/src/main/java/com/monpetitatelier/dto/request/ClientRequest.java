package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ClientRequest {

    @NotBlank
    private String firstName;

    @NotBlank
    private String lastName;

    private String email;

    private String phone;

    private String addressLine1;

    private String zipCode;

    private String city;

    private String notes;

    /** Client professionnel. Chaîne vide : efface la valeur ; absent : inchangé. */
    @Size(max = 200)
    private String companyName;

    @Pattern(regexp = "^$|\\d{9}", message = "Le SIREN compte 9 chiffres")
    private String siren;

    @Pattern(regexp = "^$|[A-Z]{2}[0-9A-Z]{2,13}", message = "Numéro de TVA intracommunautaire invalide")
    private String vatNumber;

    private boolean consentGiven;

    private boolean emailOptOut;
}

