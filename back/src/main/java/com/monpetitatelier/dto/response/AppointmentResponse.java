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


    private UUID clientId;

    private UUID vehicleId;

    private UUID serviceId;

    private UUID mechanicId;

    private UUID linkedQuoteId;

    private String linkedQuoteNumber;

    private UUID linkedInvoiceId;

    private String linkedInvoiceNumber;

    private UUID linkedRepairOrderId;

    private String linkedRepairOrderNumber;

    private String linkedRepairOrderStatus;

    /** Rien à facturer pour ce rendez-vous, d'après l'atelier. */
    private boolean billingWaived;

    private LocalDateTime createdAt;
}
