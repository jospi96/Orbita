package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Recensione scritta dalla pagina dell'ordine; {@code author} e' il nome che si vedra' nel negozio. */
public record ReviewSubmitRequest(
        @NotBlank @Size(max = 64) String productCode,
        @Min(1) @Max(5) int rating,
        @Nullable @Size(max = 150) String title,
        @Nullable @Size(max = 2000) String body,
        @Nullable @Size(max = 100) String author) {}
