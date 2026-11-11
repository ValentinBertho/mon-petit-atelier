package com.monpetitatelier.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Carnet de santé d'un véhicule : les points d'inspection encore à suivre et l'historique du
 * kilométrage reconstitué depuis les OR et les PV de réception.
 */
public record VehicleHealthResponse(
        List<Finding> openFindings,
        List<MileageReading> mileageHistory,
        Integer estimatedAnnualMileage) {

    /**
     * Point ORANGE ou ROUGE de la dernière inspection où il apparaît. {@code since} est la date de
     * la première inspection d'affilée où il était déjà hors du vert.
     */
    public record Finding(
            UUID itemId,
            String category,
            String label,
            String status,
            String notes,
            String photoUrl,
            LocalDate since,
            LocalDate lastSeen,
            UUID repairOrderId,
            String repairOrderNumber) {
    }

    /** {@code source} : ENTRY (entrée d'OR), EXIT (sortie d'OR) ou RECEPTION (PV de réception). */
    public record MileageReading(
            LocalDate date,
            int mileage,
            String source,
            UUID repairOrderId,
            String reference,
            boolean lowerThanPrevious) {
    }
}
