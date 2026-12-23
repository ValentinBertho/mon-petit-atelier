package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GaragePublicResponse {

    private String name;

    private String slug;

    private String addressLine1;

    private String zipCode;

    private String city;

    private String phone;

    private String email;

    private String description;

    private String logoUrl;
    private String coverPhotoUrl;
    /** Absente : façade proposée par le site. */
    private FacadeResponse facade;

    private List<GarageServiceResponse> services;

    private List<AvailabilityResponse> availabilities;

    /** Comma-separated certifications/badges displayed on the public page. */
    private String certifications;
    /** False when the BOOKING module is disabled: the front must hide the booking funnel. */
    private boolean bookingEnabled;
    /** AUTO, MOTO, CYCLE, MULTI : un atelier vélo demande un vélo, pas une immatriculation. */
    private String garageType;
    /** Fermetures des soixante prochains jours, jours fériés compris. */
    private List<PublicClosureResponse> upcomingClosures;
    /** Page à montrer dans les moteurs de recherche : ni un essai, ni une démonstration, ni une page vide. */
    private boolean indexable;
}
