package it.orbita.identity.dto;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

import it.orbita.identity.model.SystemRole;

/**
 * Modifica di un membro: dati dell'account e profili. I dati dell'account si cambiano solo se
 * {@link MemberResponse#accountEditable()}; altrimenti vanno rimandati uguali.
 */
public record UpdateMemberRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String displayName,
        @Nullable @Size(max = 30) String phone,
        Set<SystemRole> roles,
        Set<UUID> profileIds) {

    public UpdateMemberRequest {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        profileIds = profileIds == null ? Set.of() : Set.copyOf(profileIds);
    }
}
