package it.orbita.identity.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import it.orbita.identity.model.SystemRole;

/** Accesso di un utente a un'azienda, visto dal super admin. */
public record PlatformUserAccess(
        UUID tenantId, String tenantName, boolean active, Set<SystemRole> roles, List<String> profiles) {

    public PlatformUserAccess {
        roles = Set.copyOf(roles);
        profiles = List.copyOf(profiles);
    }
}
