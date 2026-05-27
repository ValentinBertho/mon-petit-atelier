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
public class VehicleReceptionResponse {

    private UUID id;
    private UUID vehicleId;
    private UUID clientId;
    private UUID repairOrderId;
    private String type;
    private Integer mileage;
    private String fuelLevel;
    private String notes;
    private String performedBy;
    private LocalDateTime performedAt;
    private LocalDateTime createdAt;
    private String vehicleInfo;
    private String clientFullName;
    private List<ItemResponse> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemResponse {
        private UUID id;
        private String category;
        private String label;
        private String status;
        private String notes;
        private String photoUrl;
    }
}
