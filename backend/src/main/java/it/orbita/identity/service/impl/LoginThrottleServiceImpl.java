package it.orbita.identity.service.impl;

import java.time.Clock;
import java.time.Duration;

import org.springframework.stereotype.Service;

import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.security.AttemptLimiter;
import it.orbita.shared.security.SecurityProperties;

/**
 * Limite ai login sbagliati, per email e per indirizzo IP, tenuto in memoria: basta per una sola
 * istanza del backend. Un login riuscito azzera i tentativi dell'email, non quelli dell'IP.
 */
@Service
class LoginThrottleServiceImpl {

    private final AttemptLimiter failures;
    private final SecurityProperties.Login limits;

    LoginThrottleServiceImpl(SecurityProperties properties, Clock clock) {
        this.limits = properties.login();
        this.failures = new AttemptLimiter(limits.window(), clock);
    }

    /** Blocca il tentativo se l'email o l'IP hanno gia' troppi login sbagliati recenti. */
    void check(String email, String ip) {
        Duration byEmail = failures.waitFor("email:" + email, limits.maxFailuresPerEmail());
        Duration byIp = failures.waitFor("ip:" + ip, limits.maxFailuresPerIp());
        Duration wait = byEmail.compareTo(byIp) >= 0 ? byEmail : byIp;
        if (!wait.isZero()) {
            throw new OrbitaException(
                    IdentityErrorCode.TOO_MANY_LOGIN_ATTEMPTS,
                    "Troppi tentativi di accesso sbagliati: riprova tra " + AttemptLimiter.describe(wait));
        }
    }

    void failed(String email, String ip) {
        failures.record("email:" + email);
        failures.record("ip:" + ip);
    }

    void succeeded(String email) {
        failures.clear("email:" + email);
    }
}
