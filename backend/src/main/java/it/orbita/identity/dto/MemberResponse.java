package it.orbita.identity.dto;

import java.util.Set;
import java.util.UUID;

import it.orbita.identity.model.SystemRole;

/** Membro dello staff di un salone. */
public record MemberResponse(UUID userId, String email, String displayName, boolean active, Set<SystemRole> roles) {

    public MemberResponse {
        roles = Set.copyOf(roles);
    }
}
