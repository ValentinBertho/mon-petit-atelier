package com.monpetitatelier.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.monpetitatelier.entity.enums.VehicleType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.UUID;

/** Accueil d'un client au comptoir : une fiche connue ou un nouveau client, puis devis ou réparation. */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CounterIntakeRequest {

    public enum Target { QUOTE, REPAIR_ORDER }

    @NotNull
    private Target target;

    /** Client déjà connu. Sinon, prénom et nom créent sa fiche. */
    private UUID clientId;

    @Size(max = 100)
    private String firstName;

    @Size(max = 100)
    private String lastName;

    @Size(max = 30)
    private String phone;

    /** L'atelier a vu la fiche ressemblante et confirme que c'est une autre personne. */
    private boolean newClientConfirmed;

    private UUID vehicleId;

    @Valid
    private NewVehicle newVehicle;

    /** Ce que le client demande. */
    @Size(max = 1000)
    private String demand;

    /** Rendez-vous du jour auquel rattacher le devis ou l'ordre de réparation. */
    private UUID appointmentId;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class NewVehicle {
        @Size(max = 15)
        private String registrationNumber;
        @Size(max = 100)
        private String brand;
        @Size(max = 100)
        private String model;
        private VehicleType vehicleType;
    }
}
