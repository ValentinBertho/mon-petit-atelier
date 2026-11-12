package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.enums.ServiceCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GarageServiceResponse {

    private UUID id;

    private String name;

    private String description;

    private Integer durationMinutes;

    private BigDecimal estimatedPrice;

    private boolean active;

    private ServiceCategory category;
}
