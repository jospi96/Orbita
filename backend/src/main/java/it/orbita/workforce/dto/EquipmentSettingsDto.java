package it.orbita.workforce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/**
 * Regole sulle dotazioni.
 *
 * @param approvalLimit spesa sopra cui serve anche l'amministratore; nullo = mai
 * @param renewalNoticeDays giorni prima del rinnovo in cui la licenza si evidenzia
 */
public record EquipmentSettingsDto(
        @Nullable @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal approvalLimit,

        @NotNull @Min(0) @Max(365) Integer renewalNoticeDays) {}
