package com.monpetitatelier.util;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Jours fériés français. Les mobiles se déduisent de la date de Pâques. L'Alsace et la Moselle en ont
 * deux de plus ; ceux de l'outre-mer ne sont pas gérés.
 */
public enum PublicHoliday {

    NEW_YEAR("Jour de l'An", false),
    GOOD_FRIDAY("Vendredi saint", true),
    EASTER_MONDAY("Lundi de Pâques", false),
    LABOUR_DAY("1er Mai", false),
    VICTORY_DAY("8 Mai", false),
    ASCENSION("Ascension", false),
    WHIT_MONDAY("Lundi de Pentecôte", false),
    BASTILLE_DAY("14 Juillet", false),
    ASSUMPTION("Assomption", false),
    ALL_SAINTS("Toussaint", false),
    ARMISTICE("11 Novembre", false),
    CHRISTMAS("Noël", false),
    SAINT_STEPHEN("Saint-Étienne", true);

    private static final Set<String> ALSACE_MOSELLE = Set.of("57", "67", "68");

    private final String label;
    private final boolean alsaceMoselleOnly;

    PublicHoliday(String label, boolean alsaceMoselleOnly) {
        this.label = label;
        this.alsaceMoselleOnly = alsaceMoselleOnly;
    }

    public String label() {
        return label;
    }

    /** Jours fériés de l'année dans le département de ce code postal, dans l'ordre du calendrier. */
    public static List<PublicHoliday> observedIn(String zipCode) {
        return Arrays.stream(values()).filter(holiday -> holiday.isObservedIn(zipCode)).toList();
    }

    /** Jours fériés de cette date dans ce département : deux certaines années, comme l'Ascension un 8 mai. */
    public static List<PublicHoliday> on(LocalDate date, String zipCode) {
        return observedIn(zipCode).stream().filter(holiday -> holiday.dateIn(date.getYear()).equals(date)).toList();
    }

    public boolean isObservedIn(String zipCode) {
        return !alsaceMoselleOnly
                || (zipCode != null && zipCode.trim().length() == 5 && ALSACE_MOSELLE.contains(zipCode.trim().substring(0, 2)));
    }

    public LocalDate dateIn(int year) {
        return switch (this) {
            case NEW_YEAR -> LocalDate.of(year, 1, 1);
            case GOOD_FRIDAY -> easter(year).minusDays(2);
            case EASTER_MONDAY -> easter(year).plusDays(1);
            case LABOUR_DAY -> LocalDate.of(year, 5, 1);
            case VICTORY_DAY -> LocalDate.of(year, 5, 8);
            case ASCENSION -> easter(year).plusDays(39);
            case WHIT_MONDAY -> easter(year).plusDays(50);
            case BASTILLE_DAY -> LocalDate.of(year, 7, 14);
            case ASSUMPTION -> LocalDate.of(year, 8, 15);
            case ALL_SAINTS -> LocalDate.of(year, 11, 1);
            case ARMISTICE -> LocalDate.of(year, 11, 11);
            case CHRISTMAS -> LocalDate.of(year, 12, 25);
            case SAINT_STEPHEN -> LocalDate.of(year, 12, 26);
        };
    }

    /** Prochaine date de ce jour férié, aujourd'hui compris. */
    public LocalDate nextFrom(LocalDate today) {
        LocalDate thisYear = dateIn(today.getYear());
        return thisYear.isBefore(today) ? dateIn(today.getYear() + 1) : thisYear;
    }

    /** Dimanche de Pâques (calendrier grégorien, algorithme de Butcher et Meeus). */
    private static LocalDate easter(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = (h + l - 7 * m + 114) % 31 + 1;
        return LocalDate.of(year, month, day);
    }
}
