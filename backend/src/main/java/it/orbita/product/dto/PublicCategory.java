package it.orbita.product.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Categoria per la vetrina, con il nome nella lingua richiesta. */
public record PublicCategory(
        UUID id, String name, String slug, @Nullable UUID parentId, int sortOrder) {}
