package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;

/** Riga dell'elenco prodotti: titolo nella lingua predefinita e fascia di prezzo delle varianti attive. */
public record ProductSummaryResponse(
        UUID id,
        String code,
        String title,
        ProductType type,
        ProductStatus status,
        @Nullable String brandName,
        int variantCount,
        @Nullable BigDecimal minPrice,
        @Nullable BigDecimal maxPrice) {}
