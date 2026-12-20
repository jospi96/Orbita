package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductType;

/**
 * Dati del prodotto. Alla creazione, senza attributi, {@code price} crea la variante predefinita con
 * lo stesso codice del prodotto; con gli attributi le varianti si generano dopo.
 */
public record ProductRequest(
        @NotBlank @Size(max = 64) String code,
        @NotNull ProductType type,
        @Nullable UUID brandId,

        @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal vatRate,

        @Nullable @Size(max = 100) String deliveryExtension,
        @Nullable Set<UUID> categoryIds,
        @NotEmpty List<@Valid TranslationDto> translations,

        @Nullable @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal price,

        @Nullable @Size(max = 64) String barcode) {

    public Set<UUID> categoryIdsOrEmpty() {
        return categoryIds == null ? Set.of() : categoryIds;
    }
}
