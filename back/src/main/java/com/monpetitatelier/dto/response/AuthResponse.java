package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {

    private String token;

    private String refreshToken;

    private String email;

    private String firstName;

    private String lastName;

    private String role;

    private UUID garageId;

    private UUID clientId;

    /** Populated only for magic-link authentication — front-end redirect target. */
    private String redirectUrl;

    private List<String> activeModules;
}
