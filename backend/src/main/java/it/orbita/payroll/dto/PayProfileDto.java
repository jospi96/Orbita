package it.orbita.payroll.dto;

import java.math.BigDecimal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Dati fiscali di una persona per i cedolini di un anno. */
public record PayProfileDto(
        @Nullable @Size(max = 100) String region,
        @Nullable @Size(max = 100) String town,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal otherIncome,

        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal otherDeductions,

        boolean bonuses,
        boolean fixedTerm,
        @NotNull @Valid LocalDuesDto dues,
        @NotNull @Valid YearOpeningDto opening,
        @Nullable @Valid PensionChoiceDto pension) {}
