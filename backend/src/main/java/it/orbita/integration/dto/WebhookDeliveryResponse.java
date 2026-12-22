package it.orbita.integration.dto;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.integration.model.DeliveryStatus;
import it.orbita.integration.model.WebhookEvent;

public record WebhookDeliveryResponse(
        UUID id,
        WebhookEvent event,
        String body,
        DeliveryStatus status,
        int attempts,
        Instant createdAt,
        @Nullable Instant nextAttemptAt,
        @Nullable Instant deliveredAt,
        @Nullable Integer responseCode,
        @Nullable String error) {}
