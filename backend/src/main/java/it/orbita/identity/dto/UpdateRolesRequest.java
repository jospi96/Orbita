package it.orbita.identity.dto;

import java.util.Set;

import jakarta.validation.constraints.NotEmpty;

import it.orbita.identity.model.SystemRole;

public record UpdateRolesRequest(@NotEmpty Set<SystemRole> roles) {

    public UpdateRolesRequest {
        roles = roles == null ? null : Set.copyOf(roles);
    }
}
