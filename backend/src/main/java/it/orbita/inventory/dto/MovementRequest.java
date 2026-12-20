package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.MovementType;

/**
 * Movimento manuale: carico ({@code RECEIPT}), reso ({@code RETURN}) o rettifica
 * ({@code ADJUSTMENT}). Per carico e reso {@code quantity} sono i pezzi che entrano; per la
 * rettifica e' la giacenza contata, che sostituisce quella registrata.
 */
public record MovementRequest(
        @NotNull MovementType type,
        @NotNull UUID warehouseId,
        @NotNull UUID variantId,
        @Min(0) int quantity,

        @DecimalMin("0") @Digits(integer = 8, fraction = 4) @Nullable
        BigDecimal unitCost,

        @Size(max = 500) @Nullable String note) {}
