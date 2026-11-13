package com.monpetitatelier.entity.enums;

/**
 * Type d'un vélo (véhicule {@link VehicleType#CYCLE}). Facultatif. Libellés français :
 * {@link #label()} côté serveur, {@code bike-types.ts} côté front.
 */
public enum BikeType {
    ROAD("Vélo de route"),
    MOUNTAIN("VTT"),
    CITY("Vélo de ville"),
    ELECTRIC("Vélo électrique"),
    CARGO("Vélo cargo"),
    OTHER("Autre vélo");

    private final String label;

    BikeType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Valeur envoyée par le front ou un client d'API ; vide ou inconnue → null (champ facultatif). */
    public static BikeType parse(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return BikeType.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
