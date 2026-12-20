package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.OrderStatus;

public record OrderSummaryResponse(
        UUID id,
        String number,
        OrderStatus status,
        Instant placedAt,
        String customerName,
        String email,
        BigDecimal total,
        String currency,
        String paymentMethod,
        DeliveryMethod deliveryMethod,
        boolean invoiceRequested) {}
