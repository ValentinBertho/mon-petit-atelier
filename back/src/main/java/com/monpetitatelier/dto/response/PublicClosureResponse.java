package com.monpetitatelier.dto.response;

import java.time.LocalDate;

/**
 * Jour de fermeture annoncé sur la page publique.
 *
 * @param holiday nom du jour férié, vide pour un jour fermé par l'atelier : son motif reste interne
 */
public record PublicClosureResponse(LocalDate date, String holiday) {
}
