package com.monpetitatelier.dto.request;

import com.monpetitatelier.entity.enums.GarageType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateGarageRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Address is required")
    private String addressLine1;

    private String addressLine2;

    @NotBlank(message = "Zip code is required")
    private String zipCode;

    @NotBlank(message = "City is required")
    private String city;

    private String phone;

    @Email(message = "Email should be valid")
    private String email;

    private String website;

    private String siret;

    private GarageType garageType;

    private String subscriptionPlan;

    private String description;

    private String logoUrl;
}
