package it.orbita.appearance.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.appearance.model.MediaKind;

/** Immagine caricata, con l'URL pubblico da cui leggerla. */
public record MediaResponse(
        UUID id, @Nullable UUID tenantId, MediaKind kind, String contentType, long sizeBytes, String url) {}
