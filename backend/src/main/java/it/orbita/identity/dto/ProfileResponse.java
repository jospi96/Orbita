package it.orbita.identity.dto;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.identity.model.Permission;

/**
 * Profilo personalizzato dell'azienda.
 *
 * @param members utenti che lo hanno
 * @param grantable vero se chi legge ha tutti i permessi del profilo, e quindi puo' assegnarlo e modificarlo
 */
public record ProfileResponse(
        UUID id,
        String name,
        @Nullable String description,
        Set<Permission> permissions,
        long members,
        boolean grantable) {

    public ProfileResponse {
        permissions = Set.copyOf(permissions);
    }
}
