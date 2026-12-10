package com.monpetitatelier.entity.enums;

/** À qui l'équipe écrit depuis la messagerie admin. */
public enum AdminContactType {
    WORKSHOP_REQUEST,
    GARAGE,
    CLIENT,
    OTHER;

    public String label() {
        return switch (this) {
            case WORKSHOP_REQUEST -> "Demande d'atelier";
            case GARAGE -> "Atelier";
            case CLIENT -> "Client";
            case OTHER -> "Autre";
        };
    }
}
