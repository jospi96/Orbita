package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

public record ShopAccountLoginRequest(
        @NotBlank @Size(max = 200) String email,
        @NotBlank @Size(max = 200) String password,
        @Nullable @Size(max = 64) String cartToken) {}
