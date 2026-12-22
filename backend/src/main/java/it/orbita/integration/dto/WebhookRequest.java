package it.orbita.integration.dto;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.integration.model.WebhookEvent;

public record WebhookRequest(
        @NotBlank @Size(max = 500) String url,
        @Nullable @Size(max = 200) String description,
        @NotEmpty Set<@NotNull WebhookEvent> events,
        boolean active) {}
