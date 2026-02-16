package com.monpetitatelier.dto.request;

import jakarta.validation.constraints.Email;
import lombok.Data;

@Data
public class CheckClientRequest {

    @Email
    private String email;

    private String phone;

    private String registrationNumber;
}
