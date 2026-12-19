package it.orbita.shared.security;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Utente autenticato della richiesta corrente, letto dal token di accesso. */
public final class CurrentUser {

    private CurrentUser() {}

    /** Id dell'utente, se la richiesta porta un token valido. */
    public static Optional<UUID> id() {
        return token().map(token -> UUID.fromString(token.getToken().getSubject()));
    }

    public static boolean isSuperAdmin() {
        return token().map(token -> Boolean.TRUE.equals(token.getToken().getClaimAsBoolean(OrbitaClaims.SUPER_ADMIN)))
                .orElse(false);
    }

    /** Tenant scritto nel token (non quello scelto dal super admin con l'header). */
    public static Optional<UUID> tokenTenant() {
        return token().map(token -> token.getToken().getClaimAsString(OrbitaClaims.TENANT))
                .map(UUID::fromString);
    }

    /** Nome mostrato dell'utente, dal token. */
    public static Optional<String> displayName() {
        return token().map(token -> token.getToken().getClaimAsString(OrbitaClaims.NAME));
    }

    /** Vero se l'utente ha il permesso indicato (il super admin li ha tutti). */
    public static boolean hasAuthority(String authority) {
        return token().map(token ->
                        token.getAuthorities().stream().anyMatch(granted -> authority.equals(granted.getAuthority())))
                .orElse(false);
    }

    static Optional<JwtAuthenticationToken> token() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication instanceof JwtAuthenticationToken jwt ? Optional.of(jwt) : Optional.empty();
    }
}
