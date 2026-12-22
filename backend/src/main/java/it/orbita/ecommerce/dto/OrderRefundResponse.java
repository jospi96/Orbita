package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Rimborso; senza {@code provider} l'azienda lo fa a mano (es. bonifico). */
public record OrderRefundResponse(
        UUID id,
        @Nullable UUID returnId,
        BigDecimal amount,
        @Nullable String reason,
        @Nullable String provider,
        @Nullable String providerReference,
        Instant refundedAt) {}
