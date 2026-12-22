package it.orbita.integration.dto;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.integration.model.WebhookEvent;

/** Webhook configurato; {@code secret}, con cui verificare le firme, c'e' solo quando viene creato o cambiato. */
public record WebhookResponse(
        UUID id,
        String url,
        @Nullable String description,
        Set<WebhookEvent> events,
        boolean active,
        @Nullable String secret) {}
