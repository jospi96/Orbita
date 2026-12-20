package it.orbita.ecommerce.dto;

import org.jspecify.annotations.Nullable;

public record ShopTestimonial(
        String author,
        @Nullable String role,
        String body,
        @Nullable Integer rating) {}
