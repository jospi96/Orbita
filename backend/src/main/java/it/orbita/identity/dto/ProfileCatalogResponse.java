package it.orbita.identity.dto;

import java.util.List;
import java.util.Set;

import it.orbita.identity.model.Permission;

/**
 * Profili dell'azienda e permessi con cui crearne altri.
 *
 * @param permissions permessi disponibili con i moduli attivi e che chi legge puo' concedere
 */
public record ProfileCatalogResponse(
        List<RoleResponse> roles, List<ProfileResponse> profiles, Set<Permission> permissions) {

    public ProfileCatalogResponse {
        roles = List.copyOf(roles);
        profiles = List.copyOf(profiles);
        permissions = Set.copyOf(permissions);
    }
}
