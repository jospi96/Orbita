package it.orbita.shared.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conta i tentativi recenti per chiave (email, indirizzo IP) in una finestra mobile. Sta in memoria:
 * basta per una sola istanza del backend.
 */
public final class AttemptLimiter {

    /** Oltre questo numero di chiavi si fa pulizia di quelle scadute. */
    private static final int PURGE_THRESHOLD = 10_000;

    private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();
    private final Duration window;
    private final Clock clock;

    public AttemptLimiter(Duration window, Clock clock) {
        this.window = window;
        this.clock = clock;
    }

    public void record(String key) {
        Instant now = clock.instant();
        Deque<Instant> list = attempts.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (list) {
            prune(list, now);
            list.addLast(now);
        }
        if (attempts.size() > PURGE_THRESHOLD) {
            attempts.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    prune(e.getValue(), now);
                    return e.getValue().isEmpty();
                }
            });
        }
    }

    public void clear(String key) {
        attempts.remove(key);
    }

    /** Quanto manca prima che la chiave torni sotto il limite; zero se non e' bloccata. */
    public Duration waitFor(String key, int max) {
        Deque<Instant> list = attempts.get(key);
        if (list == null) {
            return Duration.ZERO;
        }
        Instant now = clock.instant();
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
                    .plus(window);
            return Duration.between(now, release);
        }
    }

    /** Attesa in minuti interi, almeno uno, con l'unita' per il messaggio (es. "12 minuti"). */
    public static String describe(Duration wait) {
        long minutes = Math.max(1, (wait.toSeconds() + 59) / 60);
        return minutes + (minutes == 1 ? " minuto" : " minuti");
    }

    private void prune(Deque<Instant> list, Instant now) {
        Instant limit = now.minus(window);
        while (!list.isEmpty() && !list.peekFirst().isAfter(limit)) {
            list.removeFirst();
        }
    }
}
