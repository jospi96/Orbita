package it.orbita.ecommerce.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/** Dominio (o sottodominio) da cui si raggiunge un'insegna; univoco in tutta l'installazione. */
@Entity
@Table(name = "shop_domain")
public class StorefrontDomain extends TenantScopedEntity {

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(nullable = false, length = 253, updatable = false)
    private String domain;

    protected StorefrontDomain() {}

    public StorefrontDomain(UUID storefrontId, String domain) {
        this.storefrontId = storefrontId;
        this.domain = domain;
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public String getDomain() {
        return domain;
    }
}
