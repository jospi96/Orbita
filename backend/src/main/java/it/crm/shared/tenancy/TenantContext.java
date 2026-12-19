package it.crm.shared.tenancy;

import java.util.Optional;
import java.util.UUID;

/** Tenant della richiesta corrente (ThreadLocal). Impostato da {@link TenantFilter}. */
public final class TenantContext {

    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static Optional<UUID> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static UUID require() {
        return current().orElseThrow(() -> new IllegalStateException("Nessun tenant nel contesto"));
    }

    public static void set(UUID tenantId) {
        CURRENT.set(tenantId);
    }

    public static void clear() {
        CURRENT.remove();
    }
}
