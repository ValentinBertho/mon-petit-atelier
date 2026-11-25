package com.monpetitatelier.util;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Fichier .ics d'un rendez-vous, joint aux e-mails de réservation : le client l'ajoute à son
 * agenda en un geste. Les heures sont en heure de Paris, converties en UTC.
 */
public final class CalendarInvite {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final DateTimeFormatter UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    private CalendarInvite() {}

    public static byte[] build(UUID uid, LocalDateTime start, LocalDateTime end,
                               String summary, String location, String description) {
        LocalDateTime safeEnd = end != null ? end : start.plusHours(1);
        java.util.List<String> lines = new java.util.ArrayList<>(java.util.List.of(
                "BEGIN:VCALENDAR",
                "VERSION:2.0",
                "PRODID:-//Mon Petit Atelier//Rendez-vous//FR",
                "CALSCALE:GREGORIAN",
                "METHOD:PUBLISH",
                "BEGIN:VEVENT",
                "UID:" + uid + "@monpetitatelier.app",
                "DTSTAMP:" + java.time.Instant.now().atOffset(ZoneOffset.UTC).format(UTC_STAMP),
                "DTSTART:" + utc(start),
                "DTEND:" + utc(safeEnd),
                "SUMMARY:" + text(summary)));
        if (location != null && !location.isBlank()) lines.add("LOCATION:" + text(location));
        if (description != null && !description.isBlank()) lines.add("DESCRIPTION:" + text(description));
        lines.add("END:VEVENT");
        lines.add("END:VCALENDAR");
        String ics = String.join("\r\n", lines) + "\r\n";
        return ics.getBytes(StandardCharsets.UTF_8);
    }

    private static String utc(LocalDateTime local) {
        return local.atZone(PARIS).withZoneSameInstant(ZoneOffset.UTC).format(UTC_STAMP);
    }

    /** Échappement RFC 5545 des valeurs texte. */
    static String text(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\\n").replace("\n", "\\n");
    }
}
