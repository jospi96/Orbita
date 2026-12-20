package it.orbita.product.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.model.ProductType;

/** Prodotto pubblicato, con titolo e descrizione nella lingua richiesta (o in quella predefinita). */
public record PublicProduct(
        UUID id,
        String code,
        String title,
        String slug,
        @Nullable String description,
        ProductType type,
        @Nullable UUID brandId,
        @Nullable String brand,
        BigDecimal vatRate,
        List<UUID> categoryIds,
        List<PublicImage> images,
        List<PublicVariant> variants) {}
