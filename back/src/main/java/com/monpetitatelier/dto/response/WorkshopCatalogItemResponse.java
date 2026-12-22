package com.monpetitatelier.dto.response;

import com.monpetitatelier.entity.enums.ServiceCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkshopCatalogItemResponse {

    private UUID id;
    private String name;
    private String description;
    private BigDecimal defaultPriceHt;
    private BigDecimal priceTtc;
    private BigDecimal tvaRate;
    private String lineType;
    private boolean active;
    private boolean bookable;
    private Integer durationMinutes;
    private ServiceCategory category;
    private LocalDateTime createdAt;
}
