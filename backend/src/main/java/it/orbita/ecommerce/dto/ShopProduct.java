package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.product.dto.PublicImage;
import it.orbita.product.model.ProductType;

/**
 * Prodotto in vetrina; {@code priceFrom} e' il prezzo piu' basso tra le varianti.
 *
 * @param rating voto medio delle recensioni pubblicate, con un decimale; nullo se non ce ne sono
 */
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
        List<ShopVariant> variants,
        @Nullable BigDecimal rating,
        long reviewCount) {}
