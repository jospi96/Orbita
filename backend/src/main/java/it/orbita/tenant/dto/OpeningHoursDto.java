package it.orbita.tenant.dto;

import java.time.DayOfWeek;
import java.time.LocalTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/** Fascia di apertura in un giorno della settimana. */
public record OpeningHoursDto(
        @NotNull DayOfWeek dayOfWeek,
        @NotNull LocalTime opensAt,
        @NotNull LocalTime closesAt) {

    @AssertTrue(message = "L'apertura deve precedere la chiusura")
    public boolean isOrdered() {
        return opensAt == null || closesAt == null || opensAt.isBefore(closesAt);
    }
}
