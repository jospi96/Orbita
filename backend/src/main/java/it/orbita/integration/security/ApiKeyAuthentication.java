package it.orbita.integration.security;

import java.io.Serial;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import it.orbita.integration.dto.ApiAccess;

/** Un programma esterno riconosciuto dalla sua chiave: ha i permessi della chiave, non quelli dello staff. */
class ApiKeyAuthentication extends AbstractAuthenticationToken {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient ApiAccess access;

    ApiKeyAuthentication(ApiAccess access) {
        super(access.scopes().stream()
                .map(scope -> new SimpleGrantedAuthority(scope.authority()))
                .toList());
        this.access = access;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return "";
    }

    @Override
    public Object getPrincipal() {
        return "api-key:" + access.keyId();
    }
}
