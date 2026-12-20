package it.orbita.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Modifica di una variante. Una variante non si cancella: si disattiva, perche' ordini e movimenti la citano. */
public record VariantRequest(
        @NotBlank @Size(max = 64) String code,
        @Nullable @Size(max = 64) String barcode,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal price,

        boolean active,

        @Nullable @Min(0) @Max(1_000_000) Integer weightGrams) {}
