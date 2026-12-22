package it.orbita.ecommerce.dto;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.ReviewStatus;

/** Recensione vista dal gestionale. */
public record ReviewResponse(
        UUID id,
        UUID storefrontId,
        UUID productId,
        String productCode,
        String productTitle,
        UUID orderId,
        String orderNumber,
        String author,
        String email,
        int rating,
        @Nullable String title,
        @Nullable String body,
        String language,
        ReviewStatus status,
        @Nullable String reply,
        Instant submittedAt,
        @Nullable Instant publishedAt,
        boolean showOnHome) {}
