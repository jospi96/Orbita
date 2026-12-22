package it.orbita.report.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/** Ampiezza degli intervalli in cui si divide un periodo. */
public enum Granularity {
    DAY,
    WEEK,
    MONTH;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ITALIAN);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("dd/MM", Locale.ITALIAN);
    private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final int MAX_DAILY = 31;
    private static final int MAX_WEEKLY = 26 * 7;

    /** La suddivisione che da' un numero leggibile di intervalli. */
    public static Granularity fitting(LocalDate from, LocalDate to) {
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days <= MAX_DAILY) {
            return DAY;
        }
        return days <= MAX_WEEKLY ? WEEK : MONTH;
    }

    /** Primo giorno dell'intervallo che contiene {@code day}. */
    public LocalDate start(LocalDate day) {
        return switch (this) {
            case DAY -> day;
            case WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> day.withDayOfMonth(1);
        };
    }

    public LocalDate next(LocalDate start) {
        return switch (this) {
            case DAY -> start.plusDays(1);
            case WEEK -> start.plusWeeks(1);
            case MONTH -> start.plusMonths(1);
        };
    }

    /** Nome dell'intervallo, es. "22/12/2026", "21/12 - 27/12/2026" o "dicembre 2026". */
    public String label(LocalDate start) {
        return switch (this) {
            case DAY -> DATE.format(start);
            case WEEK -> SHORT.format(start) + " - " + DATE.format(start.plusDays(6));
            case MONTH -> MONTH_NAME.format(start);
        };
    }
}
