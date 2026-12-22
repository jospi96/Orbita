package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ShopEmailVerificationRequest(
        @NotBlank @Size(max = 100) String token) {}
