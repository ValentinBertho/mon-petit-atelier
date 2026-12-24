package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** Désigne une réservation en attente de son code. Toujours dans le corps, jamais dans une adresse. */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class BookingSessionRequest {

    @NotBlank
    private String sessionToken;
}
