package com.monpetitatelier.dto.response;

import java.util.UUID;

/**
 * Fiche du garage qui ressemble à celle de la personne qui a réservé en ligne.
 *
 * @param reason          VEHICLE : la voiture du rendez-vous est sur cette fiche ; PHONE : même téléphone
 * @param vehicleLabel    véhicule tel que le garage le connaît (VEHICLE seulement)
 * @param declaredVehicle véhicule tel que la personne l'a saisi : une plaque mal tapée se voit ici
 * @param samePhone       même numéro sur les deux fiches
 * @param mergeable       faux si les deux fiches ont chacune des factures émises
 */
public record BookingMatchResponse(String reason, UUID clientId, String clientName, String clientPhone,
                                   String clientEmail, String vehicleLabel, String declaredVehicle,
                                   boolean samePhone, boolean mergeable) {
}
