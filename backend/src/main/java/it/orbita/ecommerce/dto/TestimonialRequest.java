package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Opinione di un cliente; senza lingua compare in tutte le lingue del negozio. */
public record TestimonialRequest(
        @NotBlank @Size(max = 100) String author,
        @Nullable @Size(max = 100) String role,
        @NotBlank @Size(max = 2000) String body,
        @Nullable @Min(1) @Max(5) Integer rating,
        @Nullable @Pattern(regexp = "[a-z]{2}") String language,
        @PositiveOrZero int position,
        boolean active) {}
