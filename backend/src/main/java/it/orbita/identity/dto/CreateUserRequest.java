package it.orbita.identity.dto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.identity.model.SystemRole;

/**
 * Nuovo membro dello staff del salone. Se l'email esiste gia' (la persona lavora in un altro
 * salone) l'account viene riusato e nome, telefono e password sono ignorati. Serve almeno un profilo,
 * predefinito ({@code roles}) o dell'azienda ({@code profileIds}).
 */
public record CreateUserRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String displayName,
        @Nullable @Size(min = 10, max = 200) String password,
        @Nullable @Size(max = 30) String phone,
        Set<SystemRole> roles,
        Set<UUID> profileIds) {

    public CreateUserRequest {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        profileIds = profileIds == null ? Set.of() : Set.copyOf(profileIds);
    }

    /** Utente con soli profili predefiniti. */
    public CreateUserRequest(String email, String displayName, String password, Set<SystemRole> roles) {
        this(email, displayName, password, null, roles, Set.of());
    }

    /** La password non finisce mai nei log. */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "[email=" + email + ", password=***]";
    }
}
