package it.orbita.shared.tenancy;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import it.orbita.shared.exception.CommonErrorCode;
import it.orbita.shared.exception.OrbitaException;

/**
 * Tenant della richiesta corrente (ThreadLocal), impostato da {@link TenantFilter}.
 * Per eseguire codice per conto di un tenant fuori da una richiesta usare {@link #callAs}.
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {}

    public static Optional<UUID> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static UUID require() {
        return current()
                .orElseThrow(() -> new OrbitaException(
                        CommonErrorCode.TENANT_REQUIRED, "Scegli prima un salone o un negozio dal selettore in alto"));
    }

    public static void set(UUID tenantId) {
        CURRENT.set(tenantId);
    }

    public static void clear() {
        CURRENT.remove();
    }

    /** Esegue {@code action} con {@code tenantId} come tenant corrente e ripristina il precedente. */
    public static <T> T callAs(UUID tenantId, Supplier<T> action) {
        UUID previous = CURRENT.get();
        CURRENT.set(tenantId);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    /** Variante di {@link #callAs} senza valore di ritorno. */
    public static void runAs(UUID tenantId, Runnable action) {
        callAs(tenantId, () -> {
            action.run();
            return null;
        });
    }
}
