package it.orbita.ecommerce.service.impl;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import it.orbita.shared.tenancy.DomainTenantResolver;

/**
 * Cerca i domini tra tutte le aziende: serve prima di conoscere il tenant, quindi usa SQL diretto
 * sulle tabelle del modulo invece del filtro automatico per tenant.
 */
@Service
class StorefrontDomainLookupServiceImpl implements DomainTenantResolver {

    private final JdbcClient jdbc;

    StorefrontDomainLookupServiceImpl(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * L'azienda del dominio; se il dominio e' sconosciuto e in tutta l'installazione c'e' una sola
     * azienda con un'insegna attiva, vale quella (installazione per una sola azienda, anche in locale).
     */
    @Override
    public Optional<UUID> resolve(String domain) {
        Optional<UUID> exact =
                jdbc.sql("""
                        select d.tenant_id from shop_domain d
                        join shop_storefront s on s.id = d.storefront_id
                        where d.domain = :domain and s.active
                        """).param("domain", domain).query(UUID.class).optional();
        if (exact.isPresent()) {
            return exact;
        }
        List<UUID> tenants = jdbc.sql("select distinct tenant_id from shop_storefront where active")
                .query(UUID.class)
                .list();
        return tenants.size() == 1 ? Optional.of(tenants.getFirst()) : Optional.empty();
    }

    boolean isTaken(String domain) {
        return jdbc.sql("select count(*) from shop_domain where domain = :domain")
                        .param("domain", domain)
                        .query(Long.class)
                        .single()
                > 0;
    }
}
