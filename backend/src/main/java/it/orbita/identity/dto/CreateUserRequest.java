package it.orbita.identity.dto;

import java.util.Set;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import it.orbita.identity.model.SystemRole;

/**
 * Nuovo membro dello staff del salone. Se l'email esiste gia' (la persona lavora in un altro
 * salone) l'account viene riusato e la password ignorata.
 */
public record CreateUserRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String displayName,
        @Size(min = 10, max = 200) String password,
        @NotEmpty Set<SystemRole> roles) {

    public CreateUserRequest {
        roles = roles == null ? null : Set.copyOf(roles);
    }

    /** La password non finisce mai nei log. */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[email=" + email + ", password=***]";
    }
}
