package it.orbita.appearance.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.appearance.model.MediaKind;

public record MediaResponse(
        UUID id, @Nullable UUID tenantId, MediaKind kind, String contentType, long sizeBytes, String url) {}
