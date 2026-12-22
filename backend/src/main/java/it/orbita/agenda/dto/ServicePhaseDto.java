package it.orbita.agenda.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Fase di un servizio; {@code occupiesOperator = false} indica un tempo di posa. */
public record ServicePhaseDto(
        @NotBlank @Size(max = 100) String name,
        @Positive @Max(720) int durationMinutes,
        boolean occupiesOperator) {}
