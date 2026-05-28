package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class VehicleReceptionRequest {

    @NotNull
    private UUID vehicleId;

    @NotNull
    private UUID clientId;

    private UUID repairOrderId;

    @NotBlank
    private String type;

    private Integer mileage;

    private String fuelLevel;

    private String notes;

    private String performedBy;

    @Valid
    private List<ItemRequest> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ItemRequest {
        private String category;
        private String label;
        private String status;
        private String notes;
        private String photoUrl;
    }
}
