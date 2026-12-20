package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Nuova variante: un valore per ogni attributo del prodotto (nessuno per i prodotti senza attributi). */
public record NewVariantRequest(
        @NotBlank @Size(max = 64) String code,
        @Nullable @Size(max = 64) String barcode,

        @NotNull @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal price,

        @Nullable Set<@NotNull UUID> valueIds,

        @Nullable @Min(0) @Max(1_000_000) Integer weightGrams) {

    public Set<UUID> valueIdsOrEmpty() {
        return valueIds == null ? Set.of() : valueIds;
    }
}
