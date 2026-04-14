package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InspectionReportResponse {

    private UUID id;
    private UUID repairOrderId;
    private String repairOrderNumber;
    private String clientFullName;
    private String vehicleInfo;
    private String notes;
    private LocalDateTime sentAt;
    private List<InspectionReportItemResponse> items;
    private LocalDateTime createdAt;
    /** Set only when the response is returned from generate-quote, null otherwise. */
    private UUID createdQuoteId;
}
