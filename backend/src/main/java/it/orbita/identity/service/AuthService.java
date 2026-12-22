package it.orbita.identity.service;

import java.util.UUID;

import it.orbita.identity.dto.ChangePasswordRequest;
import it.orbita.identity.dto.CurrentUserResponse;
import it.orbita.identity.dto.LoginRequest;
import it.orbita.identity.dto.TokenResponse;

/** Accesso dello staff: login con password, rinnovo e revoca dei token. */
public interface AuthService {

    /** Login con email e password; troppi tentativi sbagliati per email o IP bloccano per un po'. */
    TokenResponse login(LoginRequest request, String clientIp);

    /** Consuma il refresh token e ne emette uno nuovo insieme al token di accesso. */
    TokenResponse refresh(String refreshToken);

    /** Come {@link #refresh}, ma passa a un altro salone dell'utente. */
    TokenResponse switchTenant(String refreshToken, UUID tenantId);

    void logout(String refreshToken);

    /**
     * Cambia la propria password, chiude tutte le sessioni dell'utente e ne apre una nuova per chi l'ha
     * chiesto.
     */
    TokenResponse changePassword(UUID userId, UUID tenantId, ChangePasswordRequest request, String clientIp);

    /** Profilo e permessi dell'utente nel salone su cui sta lavorando. */
    CurrentUserResponse me(UUID userId, UUID tenantId);
}
