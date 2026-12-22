package it.orbita.ecommerce.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/** Recensione pubblicata, di chi ha comprato il prodotto. */
public record ShopReview(
        String author,
        int rating,
        @Nullable String title,
        @Nullable String body,
        String language,
        Instant publishedAt,
        @Nullable String reply) {}
