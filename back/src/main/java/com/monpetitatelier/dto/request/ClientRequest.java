package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ClientRequest {

    @NotBlank
    private String firstName;

    @NotBlank
    private String lastName;

    private String email;

    private String phone;

    private String addressLine1;

    private String zipCode;

    private String city;

    private String notes;

    private boolean consentGiven;
}
