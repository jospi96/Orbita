package it.orbita.identity.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Cambio di salone per chi appartiene a piu' saloni: consuma il refresh token e ne emette uno nuovo. */
public record SwitchTenantRequest(
        @NotBlank String refreshToken, @NotNull UUID tenantId) {}
