package it.orbita.integration.dto.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductStatus;
import it.orbita.product.model.ProductType;

/** Prodotto con testi e varianti. */
public record ApiProduct(
        UUID id,
        String code,
        ProductType type,
        ProductStatus status,
        @Nullable String brand,
        BigDecimal vatRate,
        List<Text> texts,
        List<Variant> variants) {

    public record Text(
            String language, String title, @Nullable String description) {}

    /** {@code price} e' in euro, IVA inclusa; {@code options} le scelte, es. ["M", "Rosso"]. */
    public record Variant(
            UUID id,
            String code,
            @Nullable String barcode,
            BigDecimal price,
            boolean active,
            @Nullable Integer weightGrams,
            List<String> options) {}
}
