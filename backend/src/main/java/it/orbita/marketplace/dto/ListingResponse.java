package it.orbita.marketplace.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.marketplace.model.ListingStatus;

/** Articolo su un canale con l'ultima situazione mandata; {@code error} spiega perche' e' stato rifiutato. */
public record ListingResponse(
        UUID variantId,
        String sku,
        String title,
        ListingStatus status,
        @Nullable String externalId,
        @Nullable Integer quantity,
        @Nullable BigDecimal price,
        @Nullable String error,
        @Nullable Instant syncedAt) {}
