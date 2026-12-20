package it.orbita.product.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Categoria del catalogo; senza {@code parentId} e' di primo livello. */
public record ProductCategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @Nullable UUID parentId,
        @PositiveOrZero int sortOrder) {}
