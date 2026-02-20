package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class AppointmentRequest {

    @NotNull
    private LocalDateTime startTime;

    @NotNull
    private UUID serviceId;

    private UUID clientId;

    private UUID vehicleId;

    private UUID mechanicId;

    private String clientNotes;

    private String firstName;

    private String lastName;

    private String email;

    private String phone;

    private String registrationNumber;

    private String vehicleBrand;

    private String vehicleModel;
}
