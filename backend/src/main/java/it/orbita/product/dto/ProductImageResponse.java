package it.orbita.product.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Foto del prodotto con l'URL pubblico da cui leggerla. */
public record ProductImageResponse(
        UUID id,
        UUID productId,
        @Nullable UUID variantId,
        int position,
        @Nullable String alt,
        String url) {}
