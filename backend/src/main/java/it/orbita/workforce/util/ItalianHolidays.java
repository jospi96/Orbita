package it.orbita.workforce.util;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.util.Map;
import java.util.Optional;

/** Feste nazionali italiane. Il patrono cambia da citta' a citta': lo aggiunge l'azienda. */
public final class ItalianHolidays {

    private static final Map<MonthDay, String> FIXED = Map.ofEntries(
            Map.entry(MonthDay.of(Month.JANUARY, 1), "Capodanno"),
            Map.entry(MonthDay.of(Month.JANUARY, 6), "Epifania"),
            Map.entry(MonthDay.of(Month.APRIL, 25), "Liberazione"),
            Map.entry(MonthDay.of(Month.MAY, 1), "Festa del lavoro"),
            Map.entry(MonthDay.of(Month.JUNE, 2), "Festa della Repubblica"),
            Map.entry(MonthDay.of(Month.AUGUST, 15), "Ferragosto"),
            Map.entry(MonthDay.of(Month.NOVEMBER, 1), "Ognissanti"),
            Map.entry(MonthDay.of(Month.DECEMBER, 8), "Immacolata"),
            Map.entry(MonthDay.of(Month.DECEMBER, 25), "Natale"),
            Map.entry(MonthDay.of(Month.DECEMBER, 26), "Santo Stefano"));

    /** Legge 151/2025: festa nazionale dal 2026. */
    private static final MonthDay SAINT_FRANCIS = MonthDay.of(Month.OCTOBER, 4);

    private static final int SAINT_FRANCIS_SINCE = 2026;

    private ItalianHolidays() {}

    public static Optional<String> on(LocalDate day) {
        MonthDay monthDay = MonthDay.from(day);
        if (monthDay.equals(SAINT_FRANCIS) && day.getYear() >= SAINT_FRANCIS_SINCE) {
            return Optional.of("San Francesco");
        }
        LocalDate easter = easter(day.getYear());
        if (day.equals(easter)) {
            return Optional.of("Pasqua");
        }
        if (day.equals(easter.plusDays(1))) {
            return Optional.of("Pasquetta");
        }
        return Optional.ofNullable(FIXED.get(monthDay));
    }

    /** Algoritmo gregoriano anonimo (Meeus). */
    static LocalDate easter(int year) {
        int golden = year % 19;
        int century = year / 100;
        int rest = year % 100;
        int correction = (century - (century + 8) / 25 + 1) / 3;
        int epact = (19 * golden + century - century / 4 - correction + 15) % 30;
        int weekday = (32 + 2 * (century % 4) + 2 * (rest / 4) - epact - rest % 4) % 7;
        int shift = (golden + 11 * epact + 22 * weekday) / 451;
        int sum = epact + weekday - 7 * shift + 114;
        return LocalDate.of(year, sum / 31, sum % 31 + 1);
    }
}
