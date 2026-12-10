package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.AdminContactType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class AdminConversationRequest {
    private AdminContactType contactType;
    @Size(max = 180)
    private String email;
    @Size(max = 200)
    private String name;
    private UUID workshopRequestId;
    private UUID garageId;
    private UUID userId;
    @NotBlank
    @Size(max = 200)
    private String subject;
    @NotBlank
    @Size(max = 50000)
    private String body;
}
