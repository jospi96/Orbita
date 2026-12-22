package it.orbita.agenda.service.scheduling;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;

import it.orbita.agenda.model.WorkSpan;
import it.orbita.agenda.service.scheduling.SlotFinder.Busy;
import it.orbita.agenda.service.scheduling.SlotFinder.SlotQuery;
import it.orbita.agenda.service.scheduling.SlotFinder.TimeWindow;

import static org.assertj.core.api.Assertions.assertThat;

class SlotFinderTest {

    private static final ZoneId ROME = ZoneId.of("Europe/Rome");
    private static final LocalDate DAY = LocalDate.of(2027, 1, 12);

    private static final List<WorkSpan> WORK_30 = List.of(new WorkSpan(0, 30));

    @Test
    void intersectsShiftsWithOpeningHours() {
        var result = SlotFinder.intersect(
                List.of(new TimeWindow(LocalTime.of(8, 0), LocalTime.of(14, 0))),
                List.of(
                        new TimeWindow(LocalTime.of(9, 0), LocalTime.of(12, 30)),
                        new TimeWindow(LocalTime.of(13, 30), LocalTime.of(19, 0))));

        assertThat(result)
                .containsExactly(
                        new TimeWindow(LocalTime.of(9, 0), LocalTime.of(12, 30)),
                        new TimeWindow(LocalTime.of(13, 30), LocalTime.of(14, 0)));
    }

    @Test
    void wholeDurationMustFitAndNotOverlapBusyIntervals() {
        var window = List.of(new TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 0)));
        var busy = List.of(new Busy(at(9, 30), at(10, 0)));

        var slots = SlotFinder.freeSlots(new SlotQuery(DAY, ROME, window, busy, WORK_30, 30, 15, Instant.MIN));

        assertThat(slots).containsExactly(at(9, 0), at(10, 0), at(10, 15), at(10, 30));
    }

    @Test
    void respectsMinimumNotice() {
        var window = List.of(new TimeWindow(LocalTime.of(9, 0), LocalTime.of(10, 0)));

        var slots = SlotFinder.freeSlots(new SlotQuery(DAY, ROME, window, List.of(), WORK_30, 30, 15, at(9, 20)));

        assertThat(slots).containsExactly(at(9, 30));
    }

    @Test
    void noWorkingWindowMeansNoSlots() {
        assertThat(SlotFinder.freeSlots(new SlotQuery(DAY, ROME, List.of(), List.of(), WORK_30, 30, 15, Instant.MIN)))
                .isEmpty();
    }

    private static Instant at(int hour, int minute) {
        return DAY.atTime(hour, minute).atZone(ROME).toInstant();
    }

    @Test
    void theOperatorIsFreeDuringThePause() {
        var window = List.of(new TimeWindow(LocalTime.of(10, 0), LocalTime.of(11, 15)));
        // Colore alle 10: 30 minuti di lavoro, 30 di posa, 15 di risciacquo.
        var busy = List.of(new Busy(at(10, 0), at(10, 30)), new Busy(at(11, 0), at(11, 15)));

        assertThat(SlotFinder.freeSlots(new SlotQuery(DAY, ROME, window, busy, WORK_30, 30, 15, Instant.MIN)))
                .containsExactly(at(10, 30));
        // Anche il servizio cercato puo' avere una posa, in cui cade l'altro appuntamento.
        var work = List.of(new WorkSpan(0, 15), new WorkSpan(45, 60));
        assertThat(SlotFinder.freeSlots(new SlotQuery(
                        DAY, ROME, window, List.of(new Busy(at(10, 15), at(10, 45))), work, 60, 15, Instant.MIN)))
                .containsExactly(at(10, 0));
    }

    @Test
    void overlappingWindowsGiveEachTimeOnce() {
        var windows = List.of(
                new TimeWindow(LocalTime.of(9, 0), LocalTime.of(10, 0)),
                new TimeWindow(LocalTime.of(9, 30), LocalTime.of(10, 30)));

        assertThat(SlotFinder.freeSlots(new SlotQuery(DAY, ROME, windows, List.of(), WORK_30, 30, 30, Instant.MIN)))
                .containsExactly(at(9, 0), at(9, 30), at(10, 0));
    }
}
