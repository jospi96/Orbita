package it.orbita.shared.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import org.hibernate.annotations.TenantId;

/**
 * Base per le entita' che appartengono a un tenant. Hibernate valorizza e filtra {@code tenant_id}
 * automaticamente con il tenant corrente (vedi {@link it.orbita.shared.tenancy.TenantIdentifierResolver}).
 */
@MappedSuperclass
public abstract class TenantScopedEntity extends BaseEntity {

    @TenantId
    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    public UUID getTenantId() {
        return tenantId;
    }
}
