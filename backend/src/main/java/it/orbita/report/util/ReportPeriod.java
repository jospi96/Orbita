package it.orbita.report.util;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import it.orbita.report.dto.ReportQuery;
import it.orbita.report.exception.ReportErrorCode;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.util.TimeUtils;

/** Giorni di un report, compresi gli estremi, nel fuso orario dell'azienda. */
public record ReportPeriod(LocalDate from, LocalDate to) {

    public static final ZoneId ZONE = ZoneId.of("Europe/Rome");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ITALIAN);
    private static final int DEFAULT_DAYS = 30;
    private static final int MAX_YEARS = 3;

    public static LocalDate today(Clock clock) {
        return LocalDate.ofInstant(clock.instant(), ZONE);
    }

    public static LocalDate day(Instant instant) {
        return LocalDate.ofInstant(instant, ZONE);
    }

    public static ReportPeriod of(ReportQuery query, LocalDate today) {
        LocalDate to = query.to() == null ? today : query.to();
        LocalDate from = query.from() == null ? to.minusDays(DEFAULT_DAYS - 1L) : query.from();
        if (from.isAfter(to) || from.plusYears(MAX_YEARS).isBefore(to)) {
            throw new BusinessRuleException(
                    ReportErrorCode.INVALID_PERIOD, "Scegli un periodo in ordine di data e di al massimo tre anni");
        }
        return new ReportPeriod(from, to);
    }

    /** Il periodo di pari durata subito prima. */
    public ReportPeriod previous() {
        return new ReportPeriod(from.minusDays(ChronoUnit.DAYS.between(from, to) + 1), from.minusDays(1));
    }

    public Instant start() {
        return TimeUtils.startOfDay(from, ZONE);
    }

    public Instant end() {
        return TimeUtils.endOfDay(to, ZONE);
    }

    public String label() {
        return "Dal " + format(from) + " al " + format(to);
    }

    public static String format(LocalDate day) {
        return DATE.format(day);
    }
}
