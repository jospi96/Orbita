package it.orbita.identity.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.security.SecurityProperties;

/**
 * Limite ai login sbagliati, per email e per indirizzo IP, tenuto in memoria: basta per una sola
 * istanza del backend. Un login riuscito azzera i tentativi dell'email, non quelli dell'IP.
 */
@Service
class LoginThrottleServiceImpl {

    /** Oltre questo numero di chiavi si fa pulizia di quelle scadute. */
    private static final int PURGE_THRESHOLD = 10_000;

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final SecurityProperties.Login limits;
    private final Clock clock;

    LoginThrottleServiceImpl(SecurityProperties properties, Clock clock) {
        this.limits = properties.login();
        this.clock = clock;
    }

    /** Blocca il tentativo se l'email o l'IP hanno gia' troppi login sbagliati recenti. */
    void check(String email, String ip) {
        Instant now = clock.instant();
        Duration wait = max(
                waitFor("email:" + email, limits.maxFailuresPerEmail(), now),
                waitFor("ip:" + ip, limits.maxFailuresPerIp(), now));
        if (!wait.isZero()) {
            long minutes = Math.max(1, (wait.toSeconds() + 59) / 60);
            throw new OrbitaException(
                    IdentityErrorCode.TOO_MANY_LOGIN_ATTEMPTS,
                    "Troppi tentativi di accesso sbagliati: riprova tra " + minutes
                            + (minutes == 1 ? " minuto" : " minuti"));
        }
    }

    void failed(String email, String ip) {
        Instant now = clock.instant();
        record("email:" + email, now);
        record("ip:" + ip, now);
        if (failures.size() > PURGE_THRESHOLD) {
            failures.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    prune(e.getValue(), now);
                    return e.getValue().isEmpty();
                }
            });
        }
    }

    void succeeded(String email) {
        failures.remove("email:" + email);
    }

    private void record(String key, Instant now) {
        Deque<Instant> list = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (list) {
            prune(list, now);
            list.addLast(now);
        }
    }

    /** Quanto manca prima che la chiave torni sotto il limite; zero se non e' bloccata. */
    private Duration waitFor(String key, int max, Instant now) {
        Deque<Instant> list = failures.get(key);
        if (list == null) {
            return Duration.ZERO;
        }
        synchronized (list) {
            prune(list, now);
            if (list.size() < max) {
                return Duration.ZERO;
            }
            // Si sblocca quando esce dalla finestra il tentativo che porta il conto sotto il massimo.
            Instant release = list.stream()
                    .skip(list.size() - max)
                    .findFirst()
                    .orElse(now)
                    .plus(limits.window());
            return Duration.between(now, release);
        }
    }

    private void prune(Deque<Instant> list, Instant now) {
        Instant limit = now.minus(limits.window());
        while (!list.isEmpty() && !list.peekFirst().isAfter(limit)) {
            list.removeFirst();
        }
    }

    private static Duration max(Duration a, Duration b) {
        return a.compareTo(b) >= 0 ? a : b;
    }
}
