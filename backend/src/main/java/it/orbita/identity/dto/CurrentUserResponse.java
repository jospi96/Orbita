package it.orbita.identity.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;

/**
 * Chi e' collegato e cosa puo' fare nel salone corrente.
 *
 * @param tenantId salone corrente; {@code null} per il super admin che lavora sulla piattaforma
 * @param memberships tutti i saloni dell'utente, per il selettore nel frontend
 */
public record CurrentUserResponse(
        UUID id,
        String email,
        String displayName,
        boolean superAdmin,
        @Nullable UUID tenantId,
        Set<SystemRole> roles,
        Set<Permission> permissions,
        List<TenantMembershipResponse> memberships) {

    public CurrentUserResponse {
        roles = Set.copyOf(roles);
        permissions = Set.copyOf(permissions);
        memberships = List.copyOf(memberships);
    }
}
