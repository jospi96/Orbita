package it.orbita.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import it.orbita.identity.model.Permission;
import it.orbita.shared.security.OrbitaClaims;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** Token di prova per i test MockMvc, con gli stessi claim che emette Orbita. */
public final class TestTokens {

    public static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private TestTokens() {}

    /** Membro dello staff di {@link #TENANT} con le authority indicate (ruoli o permessi). */
    public static RequestPostProcessor staff(String... authorities) {
        return staffOf(TENANT, authorities);
    }

    /** Membro dello staff di un tenant creato dal test, con le authority indicate. */
    public static RequestPostProcessor staffOf(UUID tenant, String... authorities) {
        return userOf(tenant, UUID.randomUUID(), authorities);
    }

    /** Un utente preciso di un tenant, quando conta chi e' che chiama. */
    public static RequestPostProcessor userOf(UUID tenant, UUID user, String... authorities) {
        return jwt().jwt(token -> token.subject(user.toString()).claim(OrbitaClaims.TENANT, tenant.toString()))
                .authorities(Arrays.stream(authorities)
                        .<GrantedAuthority>map(SimpleGrantedAuthority::new)
                        .toList());
    }

    /** Super admin: come nel token vero, ha tutti i permessi oltre a {@code ROLE_SUPER_ADMIN}. */
    public static RequestPostProcessor superAdmin() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(OrbitaClaims.ROLE_SUPER_ADMIN));
        Arrays.stream(Permission.values())
                .map(p -> new SimpleGrantedAuthority(p.name()))
                .forEach(authorities::add);
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim(OrbitaClaims.SUPER_ADMIN, true))
                .authorities(authorities);
    }
}
