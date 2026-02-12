package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Request for creating an appointment by a non-authenticated user
 * Will create a client account if it doesn't exist
 */
@Data
public class PublicAppointmentRequest {

    @NotNull(message = "Service ID is required")
    private UUID serviceId;

    @NotNull(message = "Start time is required")
    private LocalDateTime startTime;

    private String clientNotes;

    // Client information
    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    @NotBlank(message = "Email is required")
    @Email(message = "Email should be valid")
    private String email;

    @NotBlank(message = "Phone is required")
    private String phone;

    private String addressLine1;
    private String zipCode;
    private String city;

    // Vehicle information
    @NotBlank(message = "Vehicle registration number is required")
    private String registrationNumber;

    private String brand;
    private String model;
    private Integer year;
    private String fuelType;

    // RGPD consent
    @NotNull(message = "Data processing consent is required")
    private Boolean consentGiven;
}
