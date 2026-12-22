package it.orbita.integration.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.integration.model.ApiScope;

public record ApiKeyResponse(
        UUID id,
        String name,
        String prefix,
        Set<ApiScope> scopes,
        boolean active,
        Instant createdAt,
        @Nullable Instant expiresAt,
        @Nullable Instant lastUsedAt) {}
