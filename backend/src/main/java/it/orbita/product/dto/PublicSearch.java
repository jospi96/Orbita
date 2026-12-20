package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Ricerca nella vetrina. I prezzi sono in euro (la valuta base); {@code valueIds} sono i valori di
 * attributo scelti: una variante deve averne almeno uno per ogni attributo filtrato.
 */
public record PublicSearch(
        @Nullable String query,
        @Nullable UUID categoryId,
        @Nullable UUID brandId,
        Set<UUID> valueIds,
        @Nullable BigDecimal minPrice,
        @Nullable BigDecimal maxPrice,
        PublicSort sort,
        String language,
        int page,
        int size) {

    public enum PublicSort {
        NEWEST,
        TITLE,
        PRICE_ASC,
        PRICE_DESC
    }
}
