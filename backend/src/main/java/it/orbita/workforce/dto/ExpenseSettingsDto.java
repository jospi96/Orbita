package it.orbita.workforce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/**
 * Regole di trasferte e note spese, in euro.
 *
 * @param mileageRate rimborso per chilometro con l'auto propria; nullo = non previsto
 * @param exemptItaly parte dell'indennita' giornaliera che non si tassa
 */
public record ExpenseSettingsDto(
        @Nullable @DecimalMin("0.01") @Digits(integer = 2, fraction = 4)
        BigDecimal mileageRate,

        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal allowanceItaly,

        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal allowanceAbroad,

        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal exemptItaly,

        @NotNull @DecimalMin("0") @Digits(integer = 6, fraction = 2)
        BigDecimal exemptAbroad,

        boolean receiptsRequired) {}
