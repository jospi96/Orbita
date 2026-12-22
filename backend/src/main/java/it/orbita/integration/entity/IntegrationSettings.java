package it.orbita.integration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/** Interruttori dell'azienda: finche' non li accende nessun programma esterno legge o riceve dati. */
@Entity
@Table(name = "integration_settings")
public class IntegrationSettings extends TenantScopedEntity {

    @Column(name = "api_enabled", nullable = false)
    private boolean apiEnabled;

    @Column(name = "webhooks_enabled", nullable = false)
    private boolean webhooksEnabled;

    public void update(boolean apiEnabled, boolean webhooksEnabled) {
        this.apiEnabled = apiEnabled;
        this.webhooksEnabled = webhooksEnabled;
    }

    public boolean isApiEnabled() {
        return apiEnabled;
    }

    public boolean isWebhooksEnabled() {
        return webhooksEnabled;
    }
}
