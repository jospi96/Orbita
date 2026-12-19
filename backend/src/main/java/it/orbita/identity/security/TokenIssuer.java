package it.orbita.identity.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import it.orbita.identity.entity.UserAccount;
import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;
import it.orbita.shared.security.OrbitaClaims;
import it.orbita.shared.security.SecurityProperties;

/**
 * Emette il token di accesso (JWT) e genera il refresh token: una stringa casuale di cui si salva
 * solo l'hash SHA-256.
 */
@Component
public class TokenIssuer {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final JwtEncoder encoder;
    private final SecurityProperties.Jwt settings;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public TokenIssuer(JwtEncoder encoder, SecurityProperties properties, Clock clock) {
        this.encoder = encoder;
        this.settings = properties.jwt();
        this.clock = clock;
    }

    /**
     * Token emessi. Il refresh token in chiaro va solo al client; nel database si salva
     * {@code refreshTokenHash} con la sua scadenza.
     */
    public record Issued(
            String accessToken,
            String refreshToken,
            String refreshTokenHash,
            Instant refreshTokenExpiresAt,
            long expiresInSeconds) {}

    public Issued issue(UserAccount user, UUID tenantId, Set<SystemRole> roles, Set<Permission> permissions) {
        Instant now = clock.instant();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(settings.issuer())
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(settings.accessTokenTtl()))
                .id(UUID.randomUUID().toString())
                .claim(OrbitaClaims.NAME, user.getDisplayName())
                .claim(OrbitaClaims.SUPER_ADMIN, user.isSuperAdmin())
                .claim(OrbitaClaims.AUTHORITIES, authorities(roles, permissions));
        if (tenantId != null) {
            claims.claim(OrbitaClaims.TENANT, tenantId.toString());
        }
        String accessToken = encoder.encode(JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();

        String refreshToken = newRefreshToken();
        return new Issued(
                accessToken,
                refreshToken,
                hash(refreshToken),
                now.plus(settings.refreshTokenTtl()),
                settings.accessTokenTtl().toSeconds());
    }

    public static String hash(String refreshToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(refreshToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 non disponibile", e);
        }
    }

    private String newRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static List<String> authorities(Set<SystemRole> roles, Set<Permission> permissions) {
        List<String> authorities = new ArrayList<>();
        roles.stream().map(role -> "ROLE_" + role.name()).sorted().forEach(authorities::add);
        permissions.stream().map(Permission::name).sorted().forEach(authorities::add);
        return authorities;
    }
}
