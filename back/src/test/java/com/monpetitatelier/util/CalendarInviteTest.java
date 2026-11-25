package com.monpetitatelier.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CalendarInviteTest {

    @Test
    void parisTimesAreWrittenInUtcWithEscapedText() {
        UUID id = UUID.randomUUID();
        String ics = new String(CalendarInvite.build(id,
                LocalDateTime.of(2026, 12, 3, 9, 30), LocalDateTime.of(2026, 12, 3, 10, 30),
                "Vidange, filtres - Garage des Tilleuls", "12 rue des Tilleuls, 44000 Nantes", null),
                StandardCharsets.UTF_8);

        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n").endsWith("END:VCALENDAR\r\n");
        assertThat(ics).contains("DTSTART:20261203T083000Z", "DTEND:20261203T093000Z");
        assertThat(ics).contains("UID:" + id + "@monpetitatelier.app");
        assertThat(ics).contains("SUMMARY:Vidange\\, filtres - Garage des Tilleuls");
        assertThat(ics).contains("LOCATION:12 rue des Tilleuls\\, 44000 Nantes");
        assertThat(ics).doesNotContain("DESCRIPTION", "null");
    }

    @Test
    void summerTimeIsTwoHoursAheadOfUtc() {
        String ics = new String(CalendarInvite.build(UUID.randomUUID(),
                LocalDateTime.of(2026, 7, 1, 14, 0), null, "RDV", null, "Note"), StandardCharsets.UTF_8);
        assertThat(ics).contains("DTSTART:20260701T120000Z", "DTEND:20260701T130000Z", "DESCRIPTION:Note");
    }
}
