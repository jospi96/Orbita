package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.dto.PublicImage;
import it.orbita.product.model.ProductType;

/** Prodotto in vetrina; {@code priceFrom} e' il prezzo piu' basso tra le varianti. */
public record ShopProduct(
        UUID id,
        String code,
        String title,
        String slug,
        @Nullable String description,
        ProductType type,
        @Nullable String brand,
        List<UUID> categoryIds,
        List<PublicImage> images,
        ShopPrice priceFrom,
        List<ShopVariant> variants) {}
