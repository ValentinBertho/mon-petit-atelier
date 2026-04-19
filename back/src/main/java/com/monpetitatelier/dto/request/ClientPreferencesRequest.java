package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class ClientPreferencesRequest {
    private String preferredCommunicationChannel; // EMAIL, SMS, PHONE, NONE
    private Boolean marketingConsent;
    private Boolean emailTransactionalConsent;
    private Boolean pushConsent;
    private Boolean smsConsent;
    private Boolean analyticsConsent;
}
