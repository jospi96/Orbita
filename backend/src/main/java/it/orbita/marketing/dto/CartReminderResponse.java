package it.orbita.marketing.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Promemoria mandato; l'ordine c'e' se il cliente ha comprato. */
public record CartReminderResponse(
        UUID id,
        String email,
        int step,
        BigDecimal cartTotal,
        String currency,
        Instant sentAt,
        @Nullable UUID orderId,
        @Nullable String orderNumber,
        @Nullable BigDecimal orderTotal) {}
