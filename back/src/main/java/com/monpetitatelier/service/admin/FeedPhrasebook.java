package com.monpetitatelier.service.admin;

import java.util.Map;

/**
 * Traduit une action du journal d'audit en mots pour le fil du cockpit. Seule l'action est lue,
 * jamais son détail : le fil ne montre ni numéro de document, ni nom de client, ni adresse IP.
 * Une action absente d'ici n'apparaît pas dans le fil (changements de statut redondants,
 * connexions réussies…).
 */
public final class FeedPhrasebook {

    public static final String DOCUMENTS = "documents";
    public static final String CLIENTS = "clients";
    public static final String SIGNUPS = "inscriptions";
    public static final String ADMIN = "admin";
    public static final String SECURITY = "securite";
    public static final String GDPR = "rgpd";
    public static final String TECHNICAL = "technique";

    public record Phrase(String category, String singular, String plural) {
        public String format(long count) {
            return count == 1 ? "1 " + singular : count + " " + plural;
        }
    }

    private static final Map<String, Phrase> PHRASES = Map.ofEntries(
            Map.entry("QUOTE:CREATED", new Phrase(DOCUMENTS, "devis créé", "devis créés")),
            Map.entry("QUOTE:SENT", new Phrase(DOCUMENTS, "devis envoyé", "devis envoyés")),
            Map.entry("QUOTE:ACCEPTED", new Phrase(DOCUMENTS, "devis accepté", "devis acceptés")),
            Map.entry("QUOTE:REFUSED", new Phrase(DOCUMENTS, "devis refusé", "devis refusés")),
            Map.entry("QUOTE:CANCELLED", new Phrase(DOCUMENTS, "devis annulé", "devis annulés")),
            Map.entry("QUOTE:DELETED", new Phrase(DOCUMENTS, "devis supprimé", "devis supprimés")),
            Map.entry("INVOICE:CREATED", new Phrase(DOCUMENTS, "facture préparée", "factures préparées")),
            Map.entry("INVOICE:ISSUED", new Phrase(DOCUMENTS, "facture émise", "factures émises")),
            Map.entry("INVOICE:CANCELLED", new Phrase(DOCUMENTS, "facture annulée", "factures annulées")),
            Map.entry("INVOICE:PAYMENT", new Phrase(DOCUMENTS, "règlement enregistré", "règlements enregistrés")),
            Map.entry("CREDIT_NOTE:CREATED", new Phrase(DOCUMENTS, "avoir créé", "avoirs créés")),
            Map.entry("REPAIR_ORDER:CREATED", new Phrase(DOCUMENTS, "OR ouvert", "OR ouverts")),
            Map.entry("REPAIR_ORDER:COMPLETED", new Phrase(DOCUMENTS, "OR terminé", "OR terminés")),
            Map.entry("REPAIR_ORDER:INVOICED", new Phrase(DOCUMENTS, "OR facturé", "OR facturés")),
            Map.entry("REPAIR_ORDER:CANCELLED", new Phrase(DOCUMENTS, "OR annulé", "OR annulés")),
            Map.entry("REPAIR_ORDER:DELETED", new Phrase(DOCUMENTS, "OR supprimé", "OR supprimés")),
            Map.entry("REPAIR_ORDER:QUOTE_LINES_ADDED",
                    new Phrase(DOCUMENTS, "devis complémentaire ajouté à un OR", "devis complémentaires ajoutés aux OR")),
            Map.entry("CLIENT:CREATED", new Phrase(CLIENTS, "client ajouté", "clients ajoutés")),
            Map.entry("CLIENT:UPDATED", new Phrase(CLIENTS, "fiche client modifiée", "fiches client modifiées")),
            Map.entry("CLIENT:ARCHIVED", new Phrase(CLIENTS, "client archivé", "clients archivés")),
            Map.entry("CLIENT:RESTORED", new Phrase(CLIENTS, "client restauré", "clients restaurés")),
            Map.entry("VEHICLE:CREATED", new Phrase(CLIENTS, "véhicule ajouté", "véhicules ajoutés")),
            Map.entry("VEHICLE:ARCHIVED", new Phrase(CLIENTS, "véhicule archivé", "véhicules archivés")),
            Map.entry("VEHICLE:RESTORED", new Phrase(CLIENTS, "véhicule restauré", "véhicules restaurés")),
            Map.entry("VEHICLE:DELETED", new Phrase(CLIENTS, "véhicule supprimé", "véhicules supprimés")),
            Map.entry("VEHICLE:HEALTH_FINDING_RESOLVED",
                    new Phrase(CLIENTS, "point du carnet de santé traité", "points du carnet de santé traités")),
            Map.entry("GARAGE:ONBOARDING_COMPLETED", new Phrase(SIGNUPS, "démarrage terminé", "démarrages terminés")),
            Map.entry("GARAGE:DIRECTORY_LISTED", new Phrase(SIGNUPS, "inscription à l'annuaire", "inscriptions à l'annuaire")),
            Map.entry("GARAGE:DIRECTORY_UNLISTED", new Phrase(SIGNUPS, "retrait de l'annuaire", "retraits de l'annuaire")),
            Map.entry("AUTH:DEMO_SANDBOX_STARTED", new Phrase(SIGNUPS, "essai sans inscription démarré", "essais sans inscription démarrés")),
            Map.entry("GDPR:DATA_EXPORTED", new Phrase(GDPR, "export de données personnelles", "exports de données personnelles")),
            Map.entry("GDPR:CONSENT_UPDATED", new Phrase(GDPR, "consentement modifié", "consentements modifiés")),
            Map.entry("GDPR:CONSENT_WITHDRAWN", new Phrase(GDPR, "consentement retiré", "consentements retirés")),
            Map.entry("GDPR:CLIENT_ANONYMIZED", new Phrase(GDPR, "client effacé", "clients effacés")),
            Map.entry("GDPR:EMAIL_UNSUBSCRIBED", new Phrase(GDPR, "désinscription des e-mails", "désinscriptions des e-mails")),
            Map.entry("AUTH:LOGIN_FAILED", new Phrase(SECURITY, "échec de connexion", "échecs de connexion")),
            Map.entry("AUTH:MFA_FAILED", new Phrase(SECURITY, "code de double authentification refusé", "codes de double authentification refusés")),
            Map.entry("AUTH:MFA_ENROLLED", new Phrase(SECURITY, "double authentification associée", "doubles authentifications associées")),
            Map.entry("ADMIN:IMPERSONATE_START", new Phrase(ADMIN, "session « voir en tant que » ouverte", "sessions « voir en tant que » ouvertes")),
            Map.entry("ADMIN:IMPERSONATE_BLOCKED", new Phrase(ADMIN, "action bloquée pendant un « voir en tant que »", "actions bloquées pendant un « voir en tant que »")),
            Map.entry("ADMIN:INBOX_MESSAGE_SENT", new Phrase(ADMIN, "message envoyé depuis la messagerie", "messages envoyés depuis la messagerie")),
            Map.entry("ADMIN:GARAGE_FORCE_DELETE", new Phrase(ADMIN, "atelier supprimé", "ateliers supprimés")),
            Map.entry("ADMIN:DB_RESET", new Phrase(ADMIN, "remise à zéro de la démonstration", "remises à zéro de la démonstration"))
    );

    private FeedPhrasebook() {}

    /** Les mots d'une action, ou {@code null} si elle ne va pas dans le fil. */
    public static Phrase phraseFor(String action) {
        return action == null ? null : PHRASES.get(action);
    }

    /** « Garage Martin : 3 devis créés », ou « 3 échecs de connexion » sans atelier. */
    public static String sentence(String garageName, Phrase phrase, long count) {
        String what = phrase.format(count);
        if (garageName == null || garageName.isBlank()) {
            return Character.toUpperCase(what.charAt(0)) + what.substring(1);
        }
        return garageName + " : " + what;
    }
}
