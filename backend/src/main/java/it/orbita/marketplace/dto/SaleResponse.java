package it.orbita.marketplace.dto;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import it.orbita.marketplace.model.SaleStatus;

/** Vendita fatta su un marketplace e suo effetto sul magazzino. */
public record SaleResponse(
        String orderId,
        String sku,
        @Nullable String title,
        int quantity,
        Instant orderedAt,
        SaleStatus status,
        @Nullable String problem) {}
