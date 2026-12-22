package com.monpetitatelier.service.clientimport;

import com.monpetitatelier.service.ClientLookupService;

import java.util.List;

/** Ce qu'une colonne du fichier peut contenir. Libellés affichés : {@code client-import.model.ts}. */
public enum ImportField {
    // L'ordre compte : un titre est attribué au premier champ qui le reconnaît.
    EMAIL("email", "e mail", "mail", "courriel", "adresse mail", "adresse email", "adresse e mail"),
    PHONE("telephone", "tel", "portable", "mobile", "gsm", "numero de telephone", "phone", "fixe"),
    CIVILITY("civilite", "titre", "civ"),
    COMPANY("societe", "entreprise", "raison sociale", "nom societe", "nom de la societe", "nom entreprise", "company"),
    FULL_NAME("nom prenom", "prenom nom", "nom et prenom", "prenom et nom", "nom complet", "client", "nom client",
            "nom du client", "proprietaire", "nom prenom client", "contact", "full name"),
    FIRST_NAME("prenom", "prenom client", "prenom du client", "first name"),
    LAST_NAME("nom", "nom de famille", "last name"),
    ZIP("code postal", "cp", "zip", "code postal client"),
    CITY("ville", "commune", "localite", "city"),
    ADDRESS("adresse", "adresse 1", "adresse 2", "adresse postale", "rue", "address", "complement adresse",
            "complement d adresse", "adresse ligne 1", "adresse ligne 2"),
    PLATE("immatriculation", "immat", "plaque", "plaque d immatriculation", "numero d immatriculation",
            "n immatriculation", "n d immatriculation", "no immatriculation", "immatriculation vehicule"),
    SERIAL("numero de serie", "n de serie", "n serie", "no serie", "num serie", "serial", "numero de cadre", "n cadre", "n de cadre"),
    VIN("vin", "numero vin", "n vin", "chassis", "numero de chassis", "n de chassis", "n chassis", "code vin"),
    BRAND("marque", "marque vehicule", "marque du vehicule", "marque velo", "brand"),
    MODEL("modele", "modele vehicule", "modele du vehicule", "modele velo", "model"),
    VEHICLE("vehicule", "voiture", "velo", "designation vehicule", "type vehicule", "marque modele", "marque et modele"),
    YEAR("annee", "mise en circulation", "date de mise en circulation", "date mise en circulation",
            "1ere mise en circulation", "date de 1ere mise en circulation", "date 1ere mise en circulation", "mec", "dmec", "year"),
    MILEAGE("kilometrage", "km", "kms", "kilometres", "compteur", "dernier kilometrage", "mileage"),
    FUEL("carburant", "energie", "motorisation", "fuel"),
    // « Contrôle technique » seul est ambigu (dernier ou prochain passage) : il n'est pas attribué d'office.
    MOT_DATE("prochain controle technique", "prochain ct", "date prochain ct", "date prochain controle technique",
            "echeance ct", "echeance controle technique", "validite ct", "ct valable jusqu au", "fin de validite ct"),
    NOTES("notes", "note", "remarque", "remarques", "commentaire", "commentaires", "observation", "observations");

    private final List<String> titles;

    ImportField(String... titles) {
        this.titles = List.of(titles);
    }

    /** Champ désigné par ce titre de colonne, ou {@code null}. « Tél. », « TEL 2 » et « Téléphone* » sont reconnus. */
    static ImportField fromTitle(String title) {
        String folded = ClientLookupService.fold(title);
        if (folded.isEmpty()) return null;
        ImportField exact = lookup(folded);
        return exact != null ? exact : lookup(folded.replaceFirst(" \\d$", "")
                .replaceFirst("^(telephone|tel|email|mail|numero de telephone) .*", "$1"));
    }

    private static ImportField lookup(String folded) {
        for (ImportField field : values()) {
            if (field.titles.contains(folded)) return field;
        }
        return null;
    }
}
