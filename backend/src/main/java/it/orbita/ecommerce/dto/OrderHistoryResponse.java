package it.orbita.ecommerce.dto;

import java.time.Instant;

import it.orbita.ecommerce.model.OrderStatus;

public record OrderHistoryResponse(Instant occurredAt, OrderStatus status, String description) {}
