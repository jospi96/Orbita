package it.orbita.integration.dto;

import java.time.Instant;
import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.integration.model.ApiScope;

/** Nuova chiave; senza scadenza vale finche' non si revoca. */
public record ApiKeyRequest(
        @NotBlank @Size(max = 100) String name,
        @NotEmpty Set<@NotNull ApiScope> scopes,
        @Nullable Instant expiresAt) {}
