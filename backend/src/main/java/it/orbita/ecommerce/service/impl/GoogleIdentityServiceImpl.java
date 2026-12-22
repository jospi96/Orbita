package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.util.Locale;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.shared.exception.OrbitaException;

/**
 * Verifica il token di "Accedi con Google": firma con le chiavi pubbliche di Google, emittente,
 * scadenza e destinatario, che deve essere il client ID dell'azienda.
 */
@Service
class GoogleIdentityServiceImpl {

    private static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    private final JwtDecoder decoder;

    GoogleIdentityServiceImpl(
            @Value("${orbita.shop.google.jwks-uri:https://www.googleapis.com/oauth2/v3/certs}") String jwksUri,
            Clock clock) {
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(jwksUri).build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator();
        timestamps.setClock(clock);
        nimbus.setJwtValidator(timestamps);
        this.decoder = nimbus;
    }

    /** Persona che ha fatto l'accesso; l'email e' quella verificata da Google. */
    record GoogleIdentity(
            String subject,
            String email,
            @Nullable String firstName,
            @Nullable String lastName) {}

    GoogleIdentity verify(String credential, String clientId) {
        Jwt token;
        try {
            token = decoder.decode(credential);
        } catch (JwtException e) {
            throw new OrbitaException(EcommerceErrorCode.ACCOUNT_LOGIN_FAILED, "Accesso con Google non riuscito", e);
        }
        String email = token.getClaimAsString("email");
        boolean valid = ISSUERS.contains(token.getClaimAsString("iss"))
                && token.getAudience() != null
                && token.getAudience().contains(clientId)
                && token.getExpiresAt() != null
                && email != null
                && Boolean.TRUE.equals(token.getClaimAsBoolean("email_verified"));
        if (!valid) {
            throw new OrbitaException(EcommerceErrorCode.ACCOUNT_LOGIN_FAILED, "Accesso con Google non riuscito");
        }
        return new GoogleIdentity(
                token.getSubject(),
                email.toLowerCase(Locale.ROOT),
                token.getClaimAsString("given_name"),
                token.getClaimAsString("family_name"));
    }
}
