package it.orbita.payroll.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Addizionali da trattenere in un anno: saldi dell'anno prima e acconto comunale. */
public record LocalDuesDto(
        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal region,

        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal town,

        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal townAdvance) {}
