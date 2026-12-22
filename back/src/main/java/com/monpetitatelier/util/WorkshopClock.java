package com.monpetitatelier.util;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * L'heure affichée au mur de l'atelier. Les rendez-vous sont enregistrés en heure de Paris, alors
 * que le serveur tourne en UTC : comparés à {@code LocalDateTime.now()}, les créneaux de l'heure qui
 * vient de passer restaient proposés.
 */
public final class WorkshopClock {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private WorkshopClock() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(PARIS);
    }
}
