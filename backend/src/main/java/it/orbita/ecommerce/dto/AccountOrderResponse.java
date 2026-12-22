package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.OrderStatus;

/** Ordine nell'elenco dell'account; {@code token} apre la pagina dell'ordine. */
public record AccountOrderResponse(
        String number,
        String token,
        OrderStatus status,
        @Nullable String statusName,
        Instant placedAt,
        BigDecimal total,
        String currency,
        int items) {}
