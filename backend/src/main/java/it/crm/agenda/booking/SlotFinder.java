package it.crm.agenda.booking;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Calcolo degli orari liberi di un operatore in un giorno (RF-13). Logica pura, senza database.
 * Uno slot e' valido se l'intera durata cade in una finestra di lavoro (turno intersecato con
 * l'apertura della sede) e non si sovrappone a nessun intervallo occupato.
 */
public final class SlotFinder {

    public record TimeWindow(LocalTime start, LocalTime end) {
    }

    public record Busy(Instant start, Instant end) {
        boolean overlaps(Instant from, Instant to) {
            return start.isBefore(to) && end.isAfter(from);
        }
    }

    private SlotFinder() {
    }

    /** Intersezione tra turni dell'operatore e orari di apertura della sede. */
    public static List<TimeWindow> intersect(List<TimeWindow> shifts, List<TimeWindow> openingHours) {
        List<TimeWindow> result = new ArrayList<>();
        for (TimeWindow s : shifts) {
            for (TimeWindow o : openingHours) {
                LocalTime start = s.start().isAfter(o.start()) ? s.start() : o.start();
                LocalTime end = s.end().isBefore(o.end()) ? s.end() : o.end();
                if (start.isBefore(end)) {
                    result.add(new TimeWindow(start, end));
                }
            }
        }
        return result;
    }

    public static List<Instant> freeSlots(LocalDate date, ZoneId zone, List<TimeWindow> workingWindows,
            List<Busy> busy, int durationMinutes, int granularityMinutes, Instant earliestStart) {
        Duration duration = Duration.ofMinutes(durationMinutes);
        List<Instant> slots = new ArrayList<>();
        for (TimeWindow window : workingWindows) {
            Instant windowEnd = date.atTime(window.end()).atZone(zone).toInstant();
            for (Instant start = date.atTime(window.start()).atZone(zone).toInstant();
                    !start.plus(duration).isAfter(windowEnd);
                    start = start.plus(Duration.ofMinutes(granularityMinutes))) {
                Instant from = start;
                Instant to = start.plus(duration);
                if (from.isBefore(earliestStart)) {
                    continue;
                }
                if (busy.stream().noneMatch(b -> b.overlaps(from, to))) {
                    slots.add(from);
                }
            }
        }
        return slots;
    }
}
