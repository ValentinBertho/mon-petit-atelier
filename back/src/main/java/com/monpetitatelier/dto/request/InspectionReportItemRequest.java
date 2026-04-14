package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.InspectionItemCategory;
import com.monpetitatelier.entity.enums.InspectionItemStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class InspectionReportItemRequest {

    @NotNull
    private InspectionItemCategory category;

    @NotBlank
    private String label;

    @NotNull
    private InspectionItemStatus status;

    private String notes;

    private String photoUrl;

    private boolean includeInQuote;

    private int sortOrder;

    private List<UUID> catalogItemIds = new ArrayList<>();
}
