package com.monpetitatelier.entity;

import com.monpetitatelier.entity.enums.AppointmentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "appointments", indexes = {
        @Index(name = "idx_appointment_garage_date", columnList = "garage_id, start_time"),
        @Index(name = "idx_appointment_mechanic_date", columnList = "mechanic_id, start_time"),
        @Index(name = "idx_appointment_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Appointment extends BaseEntity {

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status;

    @Column(length = 2000)
    private String notes;

    @Column(name = "client_notes", length = 2000)
    private String clientNotes;

    @Column(name = "cancellation_reason", length = 1000)
    private String cancellationReason;

    @Column(name = "cancelled_by_client")
    @Builder.Default
    private boolean cancelledByClient = false;

    /** Réservé par le client lui-même (page publique ou espace client), pas saisi par l'atelier. */
    @Column(name = "booked_online", nullable = false)
    @Builder.Default
    private boolean bookedOnline = false;

    /** L'atelier a indiqué qu'il n'y a rien à facturer (devis gratuit, geste commercial). */
    @Column(name = "billing_waived_at")
    private LocalDateTime billingWaivedAt;

    /**
     * Véhicule tel que le client l'a saisi en ligne, quand cette plaque est sur la fiche de quelqu'un
     * d'autre. Il ne voit que ce qu'il a tapé, jamais la fiche de l'autre.
     */
    @Column(name = "declared_vehicle", length = 400)
    private String declaredVehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "garage_id", nullable = false)
    private Garage garage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private Client client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    private GarageService service;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mechanic_id")
    private User mechanic;

    /** Libellé du véhicule à montrer au client (espace client, réponse de la réservation). */
    @Transient
    public String getClientVehicleLabel() {
        if (declaredVehicle != null) return declaredVehicle;
        return vehicle != null ? vehicle.getDisplayLabel() : null;
    }
}
