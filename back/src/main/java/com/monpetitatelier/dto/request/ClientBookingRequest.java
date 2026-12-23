package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ClientBookingRequest {

    @NotNull
    private LocalDateTime startTime;

    @NotNull
    private UUID serviceId;

    /** ID of an existing vehicle belonging to the client (optional). */
    private UUID vehicleId;

    /** Fallback if no vehicleId: create or find vehicle by plate. */
    @Size(max = 20)
    private String registrationNumber;
    @Size(max = 100)
    private String vehicleBrand;
    @Size(max = 100)
    private String vehicleModel;

    /** Ateliers vélo : numéro de série et type du vélo (BikeType), tous deux facultatifs. */
    @Size(max = 100)
    private String serialNumber;
    private String bikeType;

    @Size(max = 2000)
    private String clientNotes;
}
