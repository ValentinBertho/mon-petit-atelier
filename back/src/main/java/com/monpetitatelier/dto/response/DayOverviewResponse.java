package com.monpetitatelier.dto.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class DayOverviewResponse {
    private List<AppointmentResponse> appointments;
    private List<RepairOrderSummary> activeRepairOrders;
    /** Travaux terminés, pas encore facturés : véhicules à rendre. */
    private List<RepairOrderSummary> readyRepairOrders;

    @Data
    @Builder
    public static class RepairOrderSummary {
        private String id;
        private String orderNumber;
        private String status;
        private String description;
        private String clientFullName;
        private String vehicleInfo;
        private String mechanicFullName;
        private String mechanicId;
        private java.time.LocalDateTime createdAt;
    }
}
