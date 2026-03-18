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
public class InspectionReportItemResponse {

    private UUID id;
    private String category;
    private String label;
    private String status;
    private String notes;
    private String photoUrl;
    private boolean includeInQuote;
    private int sortOrder;
    private UUID serviceId;
    private String serviceName;
    private UUID catalogItemId;
    private String catalogItemName;
    private LocalDateTime createdAt;
}
