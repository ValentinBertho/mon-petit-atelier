package com.monpetitatelier.entity.enums;

public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    /**
     * Client qui ne s'est pas présenté et n'a pas prévenu.
     *
     * <p>Distinct de {@code CANCELLED} : confondre les deux empêchait de mesurer les lapins et
     * d'identifier un client récidiviste avant de lui demander un acompte à la réservation.
     */
    NO_SHOW
}
