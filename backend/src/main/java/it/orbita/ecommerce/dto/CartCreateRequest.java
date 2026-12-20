package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Pattern;

import org.jspecify.annotations.Nullable;

/** Lingua e valuta iniziali; se mancano valgono quelle predefinite dell'insegna. */
public record CartCreateRequest(
        @Nullable @Pattern(regexp = "[A-Z]{3}") String currency,
        @Nullable @Pattern(regexp = "[a-z]{2}") String language) {}
