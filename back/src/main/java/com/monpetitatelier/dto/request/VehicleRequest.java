package com.monpetitatelier.dto.request;

import com.monpetitatelier.entity.enums.VehicleType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class VehicleRequest {

    @NotBlank
    private String registrationNumber;

    private VehicleType vehicleType;

    private String brand;

    private String model;

    private Integer year;

    private String vin;

    private String fuelType;

    private Integer mileage;

    private LocalDate nextMotDate;

    private LocalDate nextServiceDate;

    private String notes;

    @NotNull
    private UUID clientId;
}
