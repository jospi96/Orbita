package it.orbita.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** {@code credential}: il token rilasciato dal pulsante "Accedi con Google" nel browser. */
public record ShopGoogleLoginRequest(
        @NotBlank @Size(max = 5000) String credential,
        @Nullable @Size(max = 64) String cartToken) {}
