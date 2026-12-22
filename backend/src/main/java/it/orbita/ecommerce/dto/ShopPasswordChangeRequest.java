package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code token}: il segreto ricevuto via email. */
public record ShopPasswordChangeRequest(
        @NotBlank @Size(max = 100) String token,
        @NotNull @Size(min = 10, max = 72) String password) {}
