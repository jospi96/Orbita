package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

public record PurchaseOrderLineRequest(
        @NotNull UUID variantId,
        @Min(1) int quantity,

        @DecimalMin("0") @Digits(integer = 8, fraction = 4) @Nullable
        BigDecimal unitCost) {}
