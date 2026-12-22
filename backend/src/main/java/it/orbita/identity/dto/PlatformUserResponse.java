package it.orbita.identity.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Account della piattaforma con le aziende in cui lavora. */
public record PlatformUserResponse(
        UUID id,
        String email,
        String displayName,
        @Nullable String phone,
        boolean active,
        boolean superAdmin,
        List<PlatformUserAccess> access) {

    public PlatformUserResponse {
        access = List.copyOf(access);
    }
}
