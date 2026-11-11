package com.monpetitatelier.entity.enums;

/**
 * Catégorie de l'opération facturée, mention obligatoire de la réforme de la facturation
 * électronique : livraisons de biens, prestations de services, ou les deux. Une facture d'atelier
 * qui mêle pièces et main-d'œuvre est {@link #MIXED}.
 */
public enum OperationCategory {
    GOODS("Livraisons de biens"),
    SERVICES("Prestations de services"),
    MIXED("Livraisons de biens et prestations de services");

    private final String label;

    OperationCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
