package it.orbita.consulting.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.shared.exception.BusinessRuleException;

/** Mesi di un report, compresi gli estremi: primo giorno del primo e ultimo giorno dell'ultimo. */
public record MonthRange(LocalDate first, LocalDate last) {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ITALIAN);
    private static final int MAX_MONTHS = 36;

    public static MonthRange of(@Nullable LocalDate from, @Nullable LocalDate to, LocalDate today) {
        LocalDate end = (to == null ? today : to).withDayOfMonth(1);
        LocalDate start = (from == null ? end : from).withDayOfMonth(1);
        if (start.isAfter(end) || !start.plusMonths(MAX_MONTHS).isAfter(end)) {
            throw new BusinessRuleException(
                    ConsultingErrorCode.INVALID_PERIOD, "Scegli mesi in ordine di data e al massimo tre anni");
        }
        return new MonthRange(start, end.plusMonths(1).minusDays(1));
    }

    public boolean includes(LocalDate day) {
        return !day.isBefore(first) && !day.isAfter(last);
    }

    public String label() {
        String start = MONTH.format(first);
        return first.plusMonths(1).isAfter(last) ? start : "Da " + start + " a " + MONTH.format(last);
    }
}
