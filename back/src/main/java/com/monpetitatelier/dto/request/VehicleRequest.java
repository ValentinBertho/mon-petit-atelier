package com.monpetitatelier.dto.request;

import com.monpetitatelier.entity.enums.VehicleType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class VehicleRequest {

    @NotBlank
    @Pattern(regexp = "^[A-Z]{2}-\\d{3}-[A-Z]{2}$|^[A-Z0-9 \\-]{2,10}$",
             message = "Format d'immatriculation invalide")
    private String registrationNumber;

    private VehicleType vehicleType;

    private String serialNumber;

    private String brand;

    private String model;

    private Integer year;

    @Size(min = 17, max = 17, message = "Le VIN doit contenir exactement 17 caractères")
    @Pattern(regexp = "^[A-HJ-NPR-Z0-9]{17}$", message = "VIN invalide (17 caractères alphanumériques, I, O, Q exclus)")
    private String vin;

    private String fuelType;

    private Integer mileage;

    private LocalDate nextMotDate;

    private LocalDate nextServiceDate;

    private String notes;

    @NotNull
    private UUID clientId;
}
