package it.orbita.product.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Valori scelti di un attributo per generare le varianti. */
public record AttributeSelection(
        @NotNull UUID attributeId, @NotEmpty List<@NotNull UUID> valueIds) {}
