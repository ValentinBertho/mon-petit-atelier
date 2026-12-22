package com.monpetitatelier.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Client déjà connu de l'atelier, avec ses véhicules et son rendez-vous du jour. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientMatchResponse {

    private UUID clientId;
    private String firstName;
    private String lastName;
    private String phone;
    private List<VehicleChoice> vehicles;
    /** Véhicule reconnu par la saisie (plaque, n° de série, marque), sinon absent. */
    private UUID matchedVehicleId;
    /** Rendez-vous du jour encore ouvert. */
    private TodayAppointment appointment;
    /** PLATE, PHONE ou NAME : ce qui correspond. Seulement pour la vérification avant création. */
    private String reason;

    public record VehicleChoice(UUID id, String label, boolean bike) {}

    public record TodayAppointment(UUID id, LocalDateTime startTime, String serviceName, UUID vehicleId) {}
}
