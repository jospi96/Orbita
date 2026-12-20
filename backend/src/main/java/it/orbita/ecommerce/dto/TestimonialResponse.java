package it.orbita.ecommerce.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record TestimonialResponse(
        UUID id,
        UUID storefrontId,
        String author,
        @Nullable String role,
        String body,
        @Nullable Integer rating,
        @Nullable String language,
        int position,
        boolean active) {}
