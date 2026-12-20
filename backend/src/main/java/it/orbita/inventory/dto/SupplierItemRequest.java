package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * Articolo di un fornitore. {@code preferred} lo rende il fornitore abituale della variante (uno solo).
 */
public record SupplierItemRequest(
        @NotNull UUID supplierId,
        @NotNull UUID variantId,
        @Size(max = 64) @Nullable String supplierCode,

        @DecimalMin("0") @Digits(integer = 8, fraction = 4) @Nullable
        BigDecimal purchasePrice,

        @Min(0) @Max(365) int leadTimeDays,
        boolean preferred) {}
