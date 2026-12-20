package it.orbita.product.dto;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Lingue del catalogo in codice ISO 639-1 (due lettere minuscole, es. "it", "en"). */
public record CatalogSettingsRequest(
        @NotBlank @Pattern(regexp = "[a-z]{2}") String defaultLanguage,
        @NotEmpty @Size(max = 30) Set<@Pattern(regexp = "[a-z]{2}") String> languages) {}
