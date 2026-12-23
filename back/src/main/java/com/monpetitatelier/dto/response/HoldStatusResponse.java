package com.monpetitatelier.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Réservation en attente de son code : rien qui identifie la personne, l'e-mail est masqué.
 *
 * @param expiresInSeconds validité restante du code, zéro s'il a expiré
 */
public record HoldStatusResponse(UUID serviceId, String serviceName, LocalDateTime startTime, LocalDateTime endTime,
                                 String email, long expiresInSeconds) {
}
