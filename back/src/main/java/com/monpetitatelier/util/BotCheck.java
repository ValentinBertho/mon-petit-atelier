package com.monpetitatelier.util;

/**
 * Anti-robot des formulaires publics, sans service tiers : un champ piège invisible qu'un humain
 * laisse vide, et un temps de remplissage minimal mesuré par la page.
 *
 * <p>Un temps absent n'est pas un motif de refus : une page encore en cache dans un navigateur
 * ne l'envoie pas. Un robot qui appelle l'API directement passe donc ce contrôle ; les limites
 * par adresse IP et par adresse e-mail restent là pour lui.
 */
public final class BotCheck {

    public static final long MIN_FILL_MILLIS = 3_000;

    private BotCheck() {
    }

    public static boolean looksAutomated(String honeypot, String fillMillis) {
        if (honeypot != null && !honeypot.isBlank()) {
            return true;
        }
        if (fillMillis == null || fillMillis.isBlank()) {
            return false;
        }
        try {
            return Long.parseLong(fillMillis.trim()) < MIN_FILL_MILLIS;
        } catch (NumberFormatException e) {
            return true;
        }
    }
}
