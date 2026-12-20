package it.orbita.product.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Foto per la vetrina; con {@code variantId} la mostra solo quella variante. */
public record PublicImage(
        String url, @Nullable UUID variantId, @Nullable String alt) {}
