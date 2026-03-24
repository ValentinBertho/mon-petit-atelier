package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RepairOrderTemplateRequest {

    @NotBlank
    private String name;

    private String description;

    @Valid
    private List<RepairOrderTemplateLineRequest> lines;
}
