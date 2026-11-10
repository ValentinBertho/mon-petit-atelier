package com.monpetitatelier.util;

/**
 * Masks personal data before it reaches the logs. Logs are shipped to a third party
 * (BetterStack), kept outside the database and untouched by GDPR erasure: an address written
 * there would survive the client's request to be forgotten.
 */
public final class LogMask {

    private LogMask() {
    }

    /** {@code marie.dupont@email.fr} → {@code m***@email.fr}: enough to tell two cases apart. */
    public static String email(String email) {
        if (email == null || email.isBlank()) return "-";
        int at = email.indexOf('@');
        if (at <= 0) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }

    /** {@code +33612345678} → {@code ***78}. */
    public static String phone(String phone) {
        if (phone == null || phone.isBlank()) return "-";
        String digits = phone.replaceAll("\\D", "");
        return digits.length() < 2 ? "***" : "***" + digits.substring(digits.length() - 2);
    }
}
