package com.monpetitatelier.util;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Origine d'une demande d'atelier : réponse à « Comment nous avez-vous connu ? » (liste fermée)
 * et valeur du paramètre {@code ?source=} de la landing. Seule une valeur courte et nettoyée est
 * gardée, jamais l'adresse de la page d'où vient le visiteur.
 */
public final class SignupSource {

    public static final String OTHER = "other";

    public static final Map<String, String> REFERRALS = new LinkedHashMap<>();
    static {
        REFERRALS.put("search", "Recherche sur internet");
        REFERRALS.put("social", "Réseaux sociaux");
        REFERRALS.put("word_of_mouth", "Bouche-à-oreille, un autre atelier");
        REFERRALS.put("supplier", "Fournisseur ou distributeur");
        REFERRALS.put("event", "Salon ou événement");
        REFERRALS.put("press", "Article ou presse");
        REFERRALS.put(OTHER, "Autre");
    }

    private static final Pattern CAMPAIGN = Pattern.compile("^[a-z0-9][a-z0-9_-]{0,39}$");
    private static final Pattern TOKEN = Pattern.compile("^[A-Za-z0-9]{16,64}$");

    private SignupSource() {}

    /** Clé connue, ou {@code null} (réponse absente ou inconnue). */
    public static String referral(String raw) {
        if (raw == null) return null;
        String key = raw.trim().toLowerCase(Locale.ROOT);
        return REFERRALS.containsKey(key) ? key : null;
    }

    /** Précision libre de « Autre », 100 caractères au plus. */
    public static String referralOther(String referral, String raw) {
        if (!OTHER.equals(referral) || raw == null || raw.isBlank()) return null;
        String value = raw.trim().replaceAll("\\s+", " ");
        return value.length() > 100 ? value.substring(0, 100) : value;
    }

    /** Valeur de ?source= en minuscules, lettres, chiffres, tiret et souligné ; sinon {@code null}. */
    public static String campaign(String raw) {
        if (raw == null) return null;
        String value = raw.trim().toLowerCase(Locale.ROOT);
        return CAMPAIGN.matcher(value).matches() ? value : null;
    }

    public static String token(String raw) {
        return raw != null && TOKEN.matcher(raw).matches() ? raw : null;
    }

    public static String label(String referral) {
        if (referral == null) return "Non renseignée";
        return REFERRALS.getOrDefault(referral, "Non renseignée");
    }
}
