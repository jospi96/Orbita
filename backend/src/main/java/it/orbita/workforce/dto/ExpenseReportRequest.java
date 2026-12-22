package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.TripArea;

/**
 * Nota spese da scrivere.
 *
 * @param targetId lavoro per cui si e' speso, fra quelli proposti
 * @param allowanceDays giorni con l'indennita' di trasferta
 */
public record ExpenseReportRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull TripArea area,
        @Nullable @Size(max = 200) String destination,
        @NotNull LocalDate startsOn,
        @NotNull LocalDate endsOn,
        @Nullable UUID targetId,

        @NotNull @DecimalMin("0") @Digits(integer = 3, fraction = 1)
        BigDecimal allowanceDays,

        @NotNull @Size(max = 200) List<@Valid ExpenseItemRequest> items) {}
