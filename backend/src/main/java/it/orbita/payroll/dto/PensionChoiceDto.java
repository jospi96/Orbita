package it.orbita.payroll.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/**
 * Iscrizione di una persona a un fondo pensione.
 *
 * @param from primo mese versato
 * @param until ultimo mese versato; nullo se continua
 * @param automatic iscritta dal silenzio-assenso
 */
public record PensionChoiceDto(
        @NotNull UUID fundId,
        @NotNull LocalDate from,
        @Nullable LocalDate until,
        boolean automatic,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 3)
        BigDecimal employeePercent,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 3)
        BigDecimal companyPercent,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 3)
        BigDecimal severancePercent) {}
