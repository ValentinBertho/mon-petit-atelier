package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.BikeType;
import com.monpetitatelier.entity.enums.VehicleType;
import com.monpetitatelier.security.EncryptedStringConverter;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "vehicles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehicle extends BaseEntity {

    @Column(name = "registration_number")
    @Convert(converter = EncryptedStringConverter.class)
    private String registrationNumber;

    @Column(name = "serial_number")
    private String serialNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false)
    @Builder.Default
    private VehicleType vehicleType = VehicleType.AUTO;

    /** Vélos seulement, facultatif. */
    @Enumerated(EnumType.STRING)
    @Column(name = "bike_type", length = 20)
    private BikeType bikeType;

    @Column
    private String brand;

    @Column
    private String model;

    @Column
    private Integer year;

    @Column
    @Convert(converter = EncryptedStringConverter.class)
    private String vin;

    @Column(name = "fuel_type")
    private String fuelType;

    @Column
    private Integer mileage;

    @Column(name = "next_mot_date")
    private LocalDate nextMotDate;

    @Column(name = "next_service_date")
    private LocalDate nextServiceDate;

    @Column(length = 1000)
    private String notes;

    @Column(name = "archived")
    @Builder.Default
    private boolean archived = false;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    /** Import qui a créé cette fiche, pour pouvoir l'annuler. */
    @Column(name = "import_id")
    private UUID importId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    /**
     * Une valeur encore préfixée "ENC:" signifie que le déchiffrement a échoué
     * (FIELD_ENCRYPTION_KEY absente, mal formée ou changée). On renvoie null plutôt que le
     * chiffré : il n'a aucun sens pour l'utilisateur et polluait listes, PDF et e-mails.
     * Hibernate accède aux champs directement, la valeur en base reste intacte.
     */
    public String getRegistrationNumber() {
        return EncryptedStringConverter.isCiphertext(registrationNumber) ? null : registrationNumber;
    }

    public String getVin() {
        return EncryptedStringConverter.isCiphertext(vin) ? null : vin;
    }

    /** Un vélo n'a ni plaque, ni kilométrage, ni contrôle technique. */
    @Transient
    public boolean isCycle() {
        return vehicleType == VehicleType.CYCLE;
    }

    /**
     * Libellé « Marque Modèle - AA-123-BB ». L'immatriculation est omise si elle est illisible.
     * Pour un vélo : « Marque Modèle - n° de série XYZ », et le type de vélo à défaut de marque.
     */
    @Transient
    public String getDisplayLabel() {
        String label = ((brand != null ? brand : "") + " " + (model != null ? model : "")).trim();
        if (isCycle()) {
            if (label.isEmpty()) {
                label = bikeType != null ? bikeType.label() : "Vélo";
            }
            return serialNumber == null || serialNumber.isBlank()
                    ? label
                    : label + " - n° de série " + serialNumber.trim();
        }
        String plate = getRegistrationNumber();
        if (plate == null || plate.isBlank()) {
            return label.isEmpty() ? null : label;
        }
        return label.isEmpty() ? plate : label + " - " + plate;
    }

    /** Ce qui identifie le véhicule sur un document : la plaque, ou le n° de série d'un vélo. */
    @Transient
    public String getIdentifier() {
        if (isCycle()) {
            return serialNumber == null || serialNumber.isBlank() ? null : serialNumber.trim();
        }
        return getRegistrationNumber();
    }

    /** Intitulé de {@link #getIdentifier()} : « Immatriculation » ou « N° de série ». */
    @Transient
    public String getIdentifierLabel() {
        return isCycle() ? "N° de série" : "Immatriculation";
    }
}
