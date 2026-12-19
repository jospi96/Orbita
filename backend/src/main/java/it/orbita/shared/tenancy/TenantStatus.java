package it.orbita.shared.tenancy;

import java.util.UUID;

/** Stato di un tenant, implementato dal modulo Tenant: un salone sospeso non risponde alle API. */
public interface TenantStatus {

    boolean isActive(UUID tenantId);
}
