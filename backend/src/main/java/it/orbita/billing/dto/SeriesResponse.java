package it.orbita.billing.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.billing.model.DocumentType;

/** Sezionale; {@code preview} e' il numero che prendera' il prossimo documento. */
public record SeriesResponse(
        UUID id,
        String name,
        DocumentType type,
        @Nullable UUID storefrontId,
        String pattern,
        boolean yearlyReset,
        long nextNumber,
        String preview) {}
