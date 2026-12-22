package it.orbita.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Password nuova scelta da un amministratore per un utente. */
public record SetPasswordRequest(
        @NotBlank @Size(min = 10, max = 200) String password) {

    /** La password non finisce mai nei log. */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[password=***]";
    }
}
