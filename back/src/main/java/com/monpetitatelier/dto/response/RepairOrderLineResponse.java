package com.monpetitatelier.dto.response;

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
public class RepairOrderLineResponse {

    private UUID id;

    private String description;

    private BigDecimal quantity;

    private BigDecimal unitPrice;

    private BigDecimal tvaRate;

    private BigDecimal totalHt;

    private BigDecimal totalTtc;

    private BigDecimal totalPrice;

    private String lineType;
}
