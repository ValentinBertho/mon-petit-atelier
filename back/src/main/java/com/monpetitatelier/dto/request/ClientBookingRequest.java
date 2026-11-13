package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class ClientBookingRequest {

    @NotNull
    private LocalDateTime startTime;

    @NotNull
    private UUID serviceId;

    /** ID of an existing vehicle belonging to the client (optional). */
    private UUID vehicleId;

    /** Fallback if no vehicleId: create or find vehicle by plate. */
    private String registrationNumber;
    private String vehicleBrand;
    private String vehicleModel;

    /** Ateliers vélo : numéro de série et type du vélo (BikeType), tous deux facultatifs. */
    private String serialNumber;
    private String bikeType;

    private String clientNotes;
}
