package it.orbita.identity.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;

import it.orbita.identity.dao.RefreshTokenRepository;

/**
 * Chiude le sessioni di un utente revocando i refresh token. Il token di accesso gia' emesso vale
 * ancora fino alla sua scadenza (pochi minuti). Va usato dentro una transazione.
 */
@Service
class SessionServiceImpl {

    private final RefreshTokenRepository refreshTokens;
    private final Clock clock;

    SessionServiceImpl(RefreshTokenRepository refreshTokens, Clock clock) {
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    void revokeAll(UUID userId) {
        Instant now = clock.instant();
        refreshTokens.findByUserIdAndRevokedAtIsNull(userId).forEach(token -> token.revoke(now));
    }
}
