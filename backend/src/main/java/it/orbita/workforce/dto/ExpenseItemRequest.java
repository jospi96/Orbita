package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.ExpenseKind;

/**
 * Spesa da scrivere.
 *
 * @param id spesa gia' presente; nullo per una nuova
 * @param amount nullo solo per l'auto propria, dove si calcola dai chilometri
 */
public record ExpenseItemRequest(
        @Nullable UUID id,
        @NotNull LocalDate day,
        @NotNull ExpenseKind kind,
        @NotBlank @Size(max = 300) String description,

        @Nullable @DecimalMin("0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal amount,

        @Nullable @DecimalMin("0.1") @Digits(integer = 6, fraction = 1)
        BigDecimal km,

        boolean traceable,
        boolean rebillable) {}
