package it.orbita.consulting.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.consulting.model.WorkUnit;

/**
 * Riga di una commessa, IVA esclusa.
 *
 * @param id riga gia' presente da modificare; nullo per una nuova
 * @param budget quantita' prevista nell'unita' della riga
 */
public record ProjectLineRequest(
        @Nullable UUID id,
        @Nullable UUID employeeId,
        @NotBlank @Size(max = 300) String description,
        @NotNull WorkUnit unit,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal rate,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal budget,

        @Nullable LocalDate startsOn,
        @Nullable LocalDate endsOn) {}
