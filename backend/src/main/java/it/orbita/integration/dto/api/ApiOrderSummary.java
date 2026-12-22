package it.orbita.integration.dto.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import it.orbita.ecommerce.model.OrderStatus;

public record ApiOrderSummary(
        UUID id,
        String number,
        OrderStatus status,
        Instant placedAt,
        String customerName,
        String email,
        BigDecimal total,
        String currency,
        boolean paid) {}
