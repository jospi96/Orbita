package it.orbita.ecommerce.dto;

import org.jspecify.annotations.Nullable;

public record ShopAccountResponse(
        String email,
        String firstName,
        String lastName,
        @Nullable String phone,
        boolean emailVerified,
        boolean hasPassword) {}
