package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Variante con i valori degli attributi che la descrivono, es. [M, Rosso]. */
public record VariantResponse(
        UUID id,
        UUID productId,
        String code,
        @Nullable String barcode,
        BigDecimal price,
        boolean active,
        @Nullable Integer weightGrams,
        List<AttributeValueResponse> values) {}
