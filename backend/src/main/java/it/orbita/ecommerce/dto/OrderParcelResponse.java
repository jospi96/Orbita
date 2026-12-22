package it.orbita.ecommerce.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record OrderParcelResponse(
        @Nullable String carrier,
        @Nullable String trackingNumber,
        @Nullable String trackingUrl,
        Instant shippedAt) {}
