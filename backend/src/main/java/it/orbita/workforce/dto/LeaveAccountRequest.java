package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/**
 * Partenza del saldo di una persona, in ore.
 *
 * @param countedFrom mese da cui si maturano ore
 * @param vacationYear ferie annue; nullo = quelle del contratto nazionale
 */
public record LeaveAccountRequest(
        @NotNull LocalDate countedFrom,
        @NotNull @DecimalMin("-2000") @DecimalMax("5000") BigDecimal vacationOpening,
        @NotNull @DecimalMin("-2000") @DecimalMax("5000") BigDecimal permitOpening,
        @Nullable @DecimalMin("0") @DecimalMax("1000") BigDecimal vacationYear,
        @Nullable @DecimalMin("0") @DecimalMax("1000") BigDecimal permitYear) {}
