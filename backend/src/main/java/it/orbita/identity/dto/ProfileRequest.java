package it.orbita.identity.dto;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.identity.model.Permission;

/** Creazione o modifica di un profilo personalizzato. */
public record ProfileRequest(
        @NotBlank @Size(max = 80) String name,
        @Nullable @Size(max = 300) String description,
        @NotEmpty Set<Permission> permissions) {

    public ProfileRequest {
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }
}
