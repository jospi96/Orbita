package it.orbita.identity.dto;

import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credenziali dello staff.
 *
 * @param tenantId salone su cui lavorare; serve solo se l'utente appartiene a piu' saloni
 */
public record LoginRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String password,
        UUID tenantId) {

    /** La password non finisce mai nei log. */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[email=" + email + ", password=***]";
    }
}
