package it.orbita.product.dto;

import java.util.UUID;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Associa la foto a una variante (facoltativo), ne sceglie la posizione e il testo alternativo. */
public record ProductImageRequest(
        @Nullable UUID variantId,
        @PositiveOrZero int position,
        @Nullable @Size(max = 200) String alt) {}
