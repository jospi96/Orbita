package it.orbita.product.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Categoria con il percorso completo, es. "Abbigliamento > T-shirt". */
public record ProductCategoryResponse(
        UUID id, String name, @Nullable UUID parentId, int sortOrder, String path) {}
