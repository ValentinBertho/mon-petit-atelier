package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class HoldSlotRequest {

    @NotNull
    private LocalDateTime startTime;

    @NotNull
    private UUID serviceId;

    @NotNull
    private Integer serviceDurationMinutes;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String firstName;

    @NotBlank
    private String lastName;

    private String phone;
    private String registrationNumber;
    private String vehicleBrand;
    private String vehicleModel;
    private String clientNotes;

    /** Used only for the OTP email body (not persisted). */
    private String garageName;
}
