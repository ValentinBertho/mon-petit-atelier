package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.enums.BikeType;
import com.monpetitatelier.entity.enums.VehicleType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleResponse {

    private UUID id;

    private String registrationNumber;

    private VehicleType vehicleType;

    private String serialNumber;

    private BikeType bikeType;

    /** « Marque Modèle - plaque », ou « - n° de série » pour un vélo. */
    private String displayLabel;

    private String brand;

    private String model;

    private Integer year;

    private String vin;

    private String fuelType;

    private Integer mileage;

    private LocalDate nextMotDate;

    private LocalDate nextServiceDate;

    private String notes;

    private UUID clientId;

    private String clientFullName;

    private LocalDateTime createdAt;

    private boolean wasExisting;

    private boolean archived;

    private LocalDateTime archivedAt;
}
