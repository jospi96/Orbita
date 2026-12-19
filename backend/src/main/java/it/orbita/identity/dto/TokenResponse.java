package it.orbita.identity.dto;

/**
 * Token emessi al login o al rinnovo.
 *
 * @param expiresIn secondi di validita' del token di accesso
 */
public record TokenResponse(
        String accessToken, String refreshToken, String tokenType, long expiresIn, CurrentUserResponse user) {}
