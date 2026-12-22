package it.orbita.workforce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * Come l'azienda stima il costo del lavoro.
 *
 * @param contributionPercent contributi a carico dell'azienda sulla retribuzione lorda
 * @param severanceDivisor divisore del TFR
 * @param holidayHours ore di festivita' in giorni lavorativi in un anno
 */
public record CostSettingsDto(
        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal contributionPercent,

        @NotNull @DecimalMin("1") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal severanceDivisor,

        @NotNull @DecimalMin("0") @DecimalMax("400") @Digits(integer = 3, fraction = 2)
        BigDecimal holidayHours) {}
