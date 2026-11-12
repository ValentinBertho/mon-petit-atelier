package com.monpetitatelier.util;

import java.util.Locale;

/**
 * Ateliers d'essai en libre accès : leurs comptes ont une adresse dans un domaine réservé qui
 * n'existe pas (RFC 2606, {@code .invalid}). Une session ouverte par un tel compte est une
 * session d'essai, et rien ne part jamais vers ce domaine.
 */
public final class DemoSandbox {

    public static final String EMAIL_DOMAIN = "essai.monpetitatelier.invalid";

    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private DemoSandbox() {
    }

    public static boolean isSandboxEmail(String email) {
        return email != null && email.trim().toLowerCase(Locale.ROOT).endsWith("@" + EMAIL_DOMAIN);
    }

    /** Vrai pendant le traitement d'une requête d'une session d'essai (et des tâches @Async qu'elle lance). */
    public static boolean isActive() {
        return Boolean.TRUE.equals(ACTIVE.get());
    }

    public static void setActive(boolean active) {
        if (active) {
            ACTIVE.set(Boolean.TRUE);
        } else {
            ACTIVE.remove();
        }
    }

    /** Recopie l'état du fil appelant dans une tâche lancée sur un autre fil. */
    public static Runnable propagate(Runnable task) {
        boolean active = isActive();
        return () -> {
            boolean previous = isActive();
            setActive(active);
            try {
                task.run();
            } finally {
                setActive(previous);
            }
        };
    }
}
