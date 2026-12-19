package it.orbita.appearance.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.appearance.model.MediaKind;

/** File ricevuto dal controller, gia' letto in memoria (le immagini sono piccole). */
public record MediaUpload(
        MediaKind kind, @Nullable UUID tenantId, @Nullable String filename, byte[] bytes) {}
