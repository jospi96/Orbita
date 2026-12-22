package it.orbita.customer.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Cliente che e' entrato con il suo account, come lo vedono gli altri moduli. */
public record CustomerIdentity(
        UUID id,
        String email,
        String firstName,
        String lastName,
        @Nullable String phone,
        boolean emailVerified,
        boolean hasPassword) {

    public String fullName() {
        return firstName + " " + lastName;
    }

    /** L'email, solo se il cliente ha dimostrato che e' sua: serve a ritrovare quello che ha fatto da ospite. */
    public @Nullable String verifiedEmail() {
        return emailVerified ? email : null;
    }
}
