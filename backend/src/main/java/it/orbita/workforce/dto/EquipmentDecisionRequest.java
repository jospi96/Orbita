package it.orbita.workforce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Risposta a una richiesta.
 *
 * @param estimatedCost spesa prevista, obbligatoria per approvare quando la richiesta non la indica
 */
public record EquipmentDecisionRequest(
        @NotNull Boolean approved,
        @Nullable @Size(max = 500) String reason,

        @Nullable @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal estimatedCost) {}
