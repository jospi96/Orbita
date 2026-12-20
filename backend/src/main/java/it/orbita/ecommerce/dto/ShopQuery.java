package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.dto.PublicSearch.PublicSort;

/** Ricerca nel negozio; i prezzi sono nella valuta scelta dal cliente. */
public record ShopQuery(
        @Nullable String query,
        @Nullable UUID categoryId,
        @Nullable UUID brandId,
        Set<UUID> valueIds,
        @Nullable BigDecimal minPrice,
        @Nullable BigDecimal maxPrice,
        PublicSort sort,
        @Nullable String language,
        @Nullable String currency,
        int page,
        int size) {}
