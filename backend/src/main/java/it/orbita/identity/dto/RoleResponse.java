package it.orbita.identity.dto;

import java.util.Set;

import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;

/** Profilo predefinito, con i permessi che da' con i moduli attivi nell'azienda. */
public record RoleResponse(SystemRole role, Set<Permission> permissions, long members, boolean grantable) {

    public RoleResponse {
        permissions = Set.copyOf(permissions);
    }
}
