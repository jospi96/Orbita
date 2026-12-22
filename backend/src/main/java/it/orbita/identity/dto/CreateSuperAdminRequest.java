package it.orbita.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nuovo super admin della piattaforma. */
public record CreateSuperAdminRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String displayName,
        @NotBlank @Size(min = 10, max = 200) String password) {

    /** La password non finisce mai nei log. */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[email=" + email + ", password=***]";
    }
}
