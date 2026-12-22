package it.orbita.integration.dto.api;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;

/** Riga dell'elenco dei prodotti; le varianti sono nella scheda. Prezzi in euro, IVA inclusa. */
public record ApiProductSummary(
        UUID id,
        String code,
        String title,
        ProductType type,
        ProductStatus status,
        @Nullable String brand,
        @Nullable BigDecimal minPrice,
        @Nullable BigDecimal maxPrice) {}
