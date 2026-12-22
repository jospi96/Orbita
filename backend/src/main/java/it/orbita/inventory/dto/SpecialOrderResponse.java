package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.SpecialOrderStatus;

/** Articolo da ordinare apposta; {@code reference} e' la vendita da cui nasce, es. il numero d'ordine. */
public record SpecialOrderResponse(
        UUID id,
        String reference,
        @Nullable String code,
        String description,
        int quantity,
        @Nullable BigDecimal unitCost,
        SpecialOrderStatus status,
        Instant askedAt,
        @Nullable Instant orderedAt) {}
