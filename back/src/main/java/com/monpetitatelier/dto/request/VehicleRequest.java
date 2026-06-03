package com.monpetitatelier.dto.request;

import com.monpetitatelier.entity.enums.VehicleType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class VehicleRequest {

    @NotBlank(message = "L'immatriculation est obligatoire")
    @Size(max = 15, message = "L'immatriculation ne doit pas dépasser 15 caractères")
    private String registrationNumber;

    private VehicleType vehicleType;

    private String serialNumber;

    private String brand;

    private String model;

    private Integer year;

    // VIN optionnel : on accepte tout code jusqu'à 17 caractères (les véhicules anciens
    // ou importés n'ont pas toujours un VIN normalisé). Pas de format imposé pour ne pas
    // bloquer la saisie ; le champ peut rester vide.
    @Size(max = 17, message = "Le VIN ne doit pas dépasser 17 caractères")
    private String vin;

    private String fuelType;

    private Integer mileage;

    private LocalDate nextMotDate;

    private LocalDate nextServiceDate;

    private String notes;

    @NotNull
    private UUID clientId;
}
