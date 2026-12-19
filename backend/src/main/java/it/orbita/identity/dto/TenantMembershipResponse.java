package it.orbita.identity.dto;

import java.util.Set;
import java.util.UUID;

import it.orbita.identity.model.SystemRole;

public record TenantMembershipResponse(UUID tenantId, Set<SystemRole> roles) {

    public TenantMembershipResponse {
        roles = Set.copyOf(roles);
    }
}
