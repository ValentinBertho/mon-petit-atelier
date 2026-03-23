package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class PushSubscriptionRequest {
    @NotBlank
    private String endpoint;
    private String p256dh;
    private String authKey;
}
