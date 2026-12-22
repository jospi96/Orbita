package it.orbita.integration.dto.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.OrderStatus;

/** {@code marketplace}: codice del marketplace da cui arriva, es. {@code MARKETPLACE_EBAY}. */
public record ApiOrderSummary(
        UUID id,
        String number,
        OrderStatus status,
        Instant placedAt,
        String customerName,
        String email,
        BigDecimal total,
        String currency,
        boolean paid,
        @Nullable String marketplace) {}
