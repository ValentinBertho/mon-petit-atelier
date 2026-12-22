package com.monpetitatelier.dto.response;

import java.util.List;

/** Relecture d'un fichier de clients : ce qui sera créé, ce qui ne le sera pas et pourquoi. */
public record ClientImportPreviewResponse(
        /** Feuille lue, si le fichier en compte plusieurs. */
        String sheetName,
        int rowCount,
        List<Column> columns,
        /** Faux tant qu'aucune colonne ne donne le nom du client. */
        boolean ready,
        int newClients,
        int newVehicles,
        int knownClients,
        int knownVehicles,
        /** Clients qui recevront bientôt un rappel de contrôle technique par e-mail. */
        int motReminders,
        List<Example> examples,
        int skippedRows,
        int warnings,
        /** Lignes non reprises d'abord, puis avertissements ; les premiers seulement. */
        List<Notice> notices) {

    public record Column(int index, String title, String example, String field) {}

    public record Example(String name, String phone, String email, String address, List<String> vehicles) {}

    public record Notice(int line, String name, String message, boolean skipped) {}
}
