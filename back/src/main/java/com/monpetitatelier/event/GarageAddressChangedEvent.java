package com.monpetitatelier.event;

import java.util.UUID;

/** L'adresse d'un atelier a été saisie ou modifiée : sa position est à recalculer. */
public record GarageAddressChangedEvent(UUID garageId) {
}
