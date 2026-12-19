package it.orbita.agenda.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/** Turno settimanale ricorrente. */
public record WorkShiftRequest(
        @NotNull UUID locationId,
        @NotNull DayOfWeek dayOfWeek,
        @NotNull LocalTime startsAt,
        @NotNull LocalTime endsAt) {

    @AssertTrue(message = "L'inizio del turno deve precedere la fine")
    public boolean isOrdered() {
        return startsAt == null || endsAt == null || startsAt.isBefore(endsAt);
    }
}
