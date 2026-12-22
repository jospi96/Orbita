package it.orbita.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cambio della propria password. */
public record ChangePasswordRequest(
        @NotBlank @Size(max = 200) String currentPassword,
        @NotBlank @Size(min = 10, max = 200) String newPassword) {

    /** La password non finisce mai nei log. */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[password=***]";
    }
}
