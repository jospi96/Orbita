package it.orbita.workforce.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Giorni di lavoro della settimana e chiusure oltre alle feste nazionali. */
public record WorkCalendarDto(
        @NotEmpty Set<@NotNull DayOfWeek> workDays,
        @NotNull @Size(max = 200) List<@Valid ClosureDto> closures) {

    public WorkCalendarDto {
        workDays = workDays == null ? Set.of() : Set.copyOf(workDays);
        closures = closures == null ? List.of() : List.copyOf(closures);
    }

    public record ClosureDto(
            @NotNull LocalDate day,
            @NotBlank @Size(max = 100) String name) {}
}
