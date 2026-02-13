package com.monpetitatelier.dto.request;

import lombok.Data;

@Data
public class ClientPreferencesRequest {
    private String preferredCommunicationChannel; // EMAIL, SMS, PHONE, NONE
    private Boolean marketingConsent;
}
