package it.orbita.identity.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.identity.model.SystemRole;

/**
 * Membro dello staff di un'azienda.
 *
 * @param active falso se l'accesso a questa azienda e' sospeso (o l'account e' disattivato)
 * @param accountEditable vero se l'azienda puo' cambiare nome, email e password: l'account e' solo suo
 * @param manageable vero se chi legge puo' modificare il membro (non se stesso, ne' chi ha piu' permessi)
 */
public record MemberResponse(
        UUID userId,
        String email,
        String displayName,
        @Nullable String phone,
        boolean active,
        Set<SystemRole> roles,
        List<ProfileSummary> profiles,
        boolean accountEditable,
        boolean manageable) {

    public MemberResponse {
        roles = Set.copyOf(roles);
        profiles = List.copyOf(profiles);
    }
}
