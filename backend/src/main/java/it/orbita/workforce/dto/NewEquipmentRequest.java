package it.orbita.workforce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.workforce.model.EquipmentUrgency;

/**
 * Richiesta di una dotazione: un articolo, una licenza oppure una descrizione.
 *
 * @param estimatedCost spesa prevista di una richiesta libera, se chi chiede la conosce
 */
public record NewEquipmentRequest(
        @Nullable UUID variantId,
        @Nullable UUID licenseId,
        @Nullable @Size(max = 300) String description,
        @NotBlank @Size(max = 1000) String motive,
        @NotNull EquipmentUrgency urgency,

        @Nullable @DecimalMin("0") @Digits(integer = 8, fraction = 2)
        BigDecimal estimatedCost) {}
