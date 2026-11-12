package com.monpetitatelier.entity.enums;

/**
 * Vocabulaire commun des prestations, partagé par tous les ateliers. Il permettra de chercher
 * « freinage » chez plusieurs ateliers alors que chacun nomme ses prestations librement.
 * Libellés et types d'atelier concernés : {@code service-categories.ts} côté front.
 */
public enum ServiceCategory {
    SERVICING,
    BRAKES,
    TYRES_WHEELS,
    TIMING_BELT,
    CLUTCH_GEARBOX,
    DRIVETRAIN,
    AIR_CONDITIONING,
    DIAGNOSTICS,
    BATTERY_ELECTRICAL,
    SUSPENSION_STEERING,
    EXHAUST,
    BODYWORK,
    GLAZING,
    MOT_PREPARATION,
    OTHER
}
