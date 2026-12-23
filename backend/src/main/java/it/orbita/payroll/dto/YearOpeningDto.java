package it.orbita.payroll.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Quanto una persona ha gia' ricevuto nell'anno prima del primo cedolino di Orbita.
 *
 * @param pension contributi al fondo pensione, della persona e dell'azienda, senza TFR
 */
public record YearOpeningDto(
        @NotNull @Min(1) @Max(12) Integer fromMonth,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal contributionBase,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal extraContribution,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal taxable,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal taxPaid,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal exemptSum,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal bonus,

        @NotNull @Min(0) @Max(366) Integer days,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal severance,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal severanceFund,

        @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal pension) {}
