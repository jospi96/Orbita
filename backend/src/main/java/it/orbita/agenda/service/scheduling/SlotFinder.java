package it.orbita.agenda.service.scheduling;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import it.orbita.shared.util.TimeUtils;

/**
 * Calcolo degli orari liberi di un operatore in un giorno (RF-13). Logica pura, senza database.
 * Uno slot e' valido se l'intera durata cade in una finestra di lavoro (turno intersecato con
 * l'apertura della sede) e non si sovrappone a nessun intervallo occupato.
 */
public final class SlotFinder {

    /** Finestra oraria locale di un giorno, [start, end). */
    public record TimeWindow(LocalTime start, LocalTime end) {}

    /** Intervallo occupato (appuntamento o assenza), [start, end). */
    public record Busy(Instant start, Instant end) {

        boolean overlaps(Instant from, Instant to) {
            return TimeUtils.overlaps(start, end, from, to);
        }
    }

    /** Parametri di ricerca degli slot di un giorno. */
    public record SlotQuery(
            LocalDate date,
            ZoneId zone,
            List<TimeWindow> workingWindows,
            List<Busy> busy,
            int durationMinutes,
            int granularityMinutes,
            Instant earliestStart) {}

    private SlotFinder() {}

    /** Intersezione tra turni dell'operatore e orari di apertura della sede. */
    public static List<TimeWindow> intersect(List<TimeWindow> shifts, List<TimeWindow> openingHours) {
        List<TimeWindow> result = new ArrayList<>();
        for (TimeWindow shift : shifts) {
            for (TimeWindow opening : openingHours) {
                LocalTime start = shift.start().isAfter(opening.start()) ? shift.start() : opening.start();
                LocalTime end = shift.end().isBefore(opening.end()) ? shift.end() : opening.end();
                if (start.isBefore(end)) {
                    result.add(new TimeWindow(start, end));
                }
            }
        }
        return result;
    }

    /** Orari di inizio liberi, in ordine, con passo {@code granularityMinutes}. */
    public static List<Instant> freeSlots(SlotQuery query) {
        Duration duration = Duration.ofMinutes(query.durationMinutes());
        Duration step = Duration.ofMinutes(query.granularityMinutes());
        List<Instant> slots = new ArrayList<>();
        for (TimeWindow window : query.workingWindows()) {
            Instant windowEnd =
                    query.date().atTime(window.end()).atZone(query.zone()).toInstant();
            Instant start =
                    query.date().atTime(window.start()).atZone(query.zone()).toInstant();
            for (; !start.plus(duration).isAfter(windowEnd); start = start.plus(step)) {
                if (isFree(start, start.plus(duration), query)) {
                    slots.add(start);
                }
            }
        }
        return slots;
    }

    private static boolean isFree(Instant from, Instant to, SlotQuery query) {
        return !from.isBefore(query.earliestStart())
                && query.busy().stream().noneMatch(busy -> busy.overlaps(from, to));
    }
}
