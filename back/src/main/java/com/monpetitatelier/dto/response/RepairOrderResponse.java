package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RepairOrderResponse {

    private UUID id;

    private String orderNumber;

    private String status;

    private String description;

    private String notes;

    private BigDecimal laborHours;

    private BigDecimal hourlyRate;

    private BigDecimal totalParts;

    private BigDecimal totalLabor;

    private BigDecimal totalAmount;

    private String clientSignatureUrl;

    private Integer mileageAtEntry;

    private Integer mileageAtExit;

    private String awaitedPart;

    private String partSupplier;

    private java.time.LocalDate partExpectedDate;

    private java.time.LocalDate nextMotDate;

    private java.time.LocalDate nextServiceDate;

    private UUID clientId;

    private String clientFullName;

    private UUID vehicleId;

    private String vehicleInfo;

    private String vehicleType;

    private String bikeType;

    private UUID mechanicId;

    private String mechanicFullName;

    private UUID appointmentId;

    private String linkedQuoteNumber;

    private UUID linkedQuoteId;

    private String linkedQuoteStatus;

    private String linkedInvoiceNumber;

    private UUID linkedInvoiceId;

    private List<RepairOrderLineResponse> lines;

    private LocalDateTime createdAt;
}
