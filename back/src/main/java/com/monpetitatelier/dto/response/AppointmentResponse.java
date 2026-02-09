package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentResponse {

    private UUID id;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String status;

    private String notes;

    private String clientNotes;

    private String clientFullName;

    private String clientPhone;

    private String vehicleInfo;

    private String serviceName;

    private Integer serviceDuration;

    private String mechanicFullName;

    private UUID linkedRepairOrderId;

    private String linkedRepairOrderNumber;

    private LocalDateTime createdAt;
}
