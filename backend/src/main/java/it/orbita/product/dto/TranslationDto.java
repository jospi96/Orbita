package it.orbita.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Titolo e descrizione del prodotto in una lingua attiva del catalogo. */
public record TranslationDto(
        @NotBlank @Pattern(regexp = "[a-z]{2}") String language,
        @NotBlank @Size(max = 200) String title,
        @Nullable @Size(max = 10000) String description) {}
