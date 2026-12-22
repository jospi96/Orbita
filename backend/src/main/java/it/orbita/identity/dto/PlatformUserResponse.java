package it.orbita.identity.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.identity.model.SystemRole;

/** Account della piattaforma con le aziende in cui lavora. */
public record PlatformUserResponse(
        UUID id,
        String email,
        String displayName,
        @Nullable String phone,
        boolean active,
        boolean superAdmin,
        List<Access> access) {

    public PlatformUserResponse {
        access = List.copyOf(access);
    }

    /** Accesso dell'utente a un'azienda. */
    public record Access(
            UUID tenantId, String tenantName, boolean active, Set<SystemRole> roles, List<String> profiles) {

        public Access {
            roles = Set.copyOf(roles);
            profiles = List.copyOf(profiles);
        }
    }
}
