package it.orbita.report.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Ogni quanto parte un report. Il periodo e' sempre l'ultimo giorno, settimana o mese completo. */
public enum ReportFrequency {
    DAILY {
        @Override
        public LocalDate periodStart(LocalDate runDay) {
            return runDay.minusDays(1);
        }

        @Override
        public LocalDate next(LocalDate after) {
            return after.plusDays(1);
        }
    },
    /** Il lunedi', con la settimana da lunedi' a domenica. */
    WEEKLY {
        @Override
        public LocalDate periodStart(LocalDate runDay) {
            return runDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .minusWeeks(1);
        }

        @Override
        public LocalDate next(LocalDate after) {
            return after.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        }
    },
    /** Il primo del mese, con il mese precedente. */
    MONTHLY {
        @Override
        public LocalDate periodStart(LocalDate runDay) {
            return runDay.withDayOfMonth(1).minusMonths(1);
        }

        @Override
        public LocalDate next(LocalDate after) {
            return after.with(TemporalAdjusters.firstDayOfNextMonth());
        }
    };

    /** Primo giorno dell'ultimo periodo completo prima di {@code runDay}. */
    public abstract LocalDate periodStart(LocalDate runDay);

    /** Primo giorno di invio dopo {@code after}. */
    public abstract LocalDate next(LocalDate after);

    /** Ultimo giorno del periodo che comincia in {@code start}. */
    public LocalDate periodEnd(LocalDate start) {
        return next(start).minusDays(1);
    }
}
