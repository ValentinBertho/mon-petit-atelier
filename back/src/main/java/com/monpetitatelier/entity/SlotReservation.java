package com.monpetitatelier.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "slot_reservations", indexes = {
    @Index(name = "idx_slot_reservations_garage_time", columnList = "garage_id, start_time, end_time"),
    @Index(name = "idx_slot_reservations_expires_at", columnList = "expires_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SlotReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "garage_id", nullable = false)
    private UUID garageId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Column(name = "session_token", nullable = false, unique = true, length = 36)
    private String sessionToken;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 30)
    private String phone;

    @Column(name = "registration_number", length = 20)
    private String registrationNumber;

    @Column(name = "vehicle_brand", length = 100)
    private String vehicleBrand;

    @Column(name = "vehicle_model", length = 100)
    private String vehicleModel;

    /** Ateliers vélo : numéro de série du cadre, à la place de la plaque. */
    @Column(name = "serial_number", length = 100)
    private String serialNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "bike_type", length = 20)
    private com.monpetitatelier.entity.enums.BikeType bikeType;

    @Column(name = "client_notes", columnDefinition = "text")
    private String clientNotes;

    @Column(name = "verification_code_hash", nullable = false)
    private String verificationCodeHash;

    @Column(nullable = false)
    @Builder.Default
    private int attempts = 0;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    @Builder.Default
    private boolean confirmed = false;

    /** Rendez-vous créé avec ce code : le même code envoyé deux fois le retrouve, au lieu d'échouer. */
    @Column(name = "appointment_id")
    private UUID appointmentId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
