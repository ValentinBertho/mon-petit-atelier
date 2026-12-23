package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class HoldSlotRequest {

    @NotNull
    private LocalDateTime startTime;

    @NotNull
    private UUID serviceId;

    @NotBlank
    @Email
    @Size(max = 254)
    private String email;

    @NotBlank
    @Size(max = 100)
    private String firstName;

    @NotBlank
    @Size(max = 100)
    private String lastName;

    @Size(max = 30)
    private String phone;

    @Size(max = 20)
    private String registrationNumber;

    @Size(max = 100)
    private String vehicleBrand;

    @Size(max = 100)
    private String vehicleModel;

    /** Ateliers vélo : numéro de série du cadre (facultatif) et type de vélo (BikeType, facultatif). */
    @Size(max = 100)
    private String serialNumber;
    private String bikeType;

    @Size(max = 2000)
    private String clientNotes;

    /** Réservation que celle-ci remplace : le client a changé d'heure ou corrigé son adresse. */
    private String previousSessionToken;
}
