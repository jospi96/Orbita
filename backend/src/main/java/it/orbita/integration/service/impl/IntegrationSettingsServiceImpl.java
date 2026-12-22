package it.orbita.integration.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.integration.dao.IntegrationSettingsRepository;
import it.orbita.integration.dto.IntegrationSettingsDto;
import it.orbita.integration.entity.IntegrationSettings;
import it.orbita.integration.service.IntegrationSettingsService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

@Service
@Transactional(readOnly = true)
class IntegrationSettingsServiceImpl implements IntegrationSettingsService {

    private final IntegrationSettingsRepository settings;
    private final TenantService tenants;
    private final ActivityLog activities;

    IntegrationSettingsServiceImpl(
            IntegrationSettingsRepository settings, TenantService tenants, ActivityLog activities) {
        this.settings = settings;
        this.tenants = tenants;
        this.activities = activities;
    }

    @Override
    public IntegrationSettingsDto get() {
        IntegrationSettings current = current();
        return new IntegrationSettingsDto(current.isApiEnabled(), current.isWebhooksEnabled());
    }

    @Override
    @Transactional
    public IntegrationSettingsDto update(IntegrationSettingsDto request) {
        IntegrationSettings current = current();
        current.update(request.apiEnabled(), request.webhooksEnabled());
        settings.save(current);
        activities.record(
                "INTEGRATION_SETTINGS_CHANGED",
                "API pubblica " + (request.apiEnabled() ? "accesa" : "spenta") + ", webhook "
                        + (request.webhooksEnabled() ? "accesi" : "spenti"));
        return request;
    }

    /** Vero se l'azienda corrente ha l'e-commerce e ha acceso l'API. */
    boolean apiAvailable() {
        return shopActive() && current().isApiEnabled();
    }

    boolean webhooksAvailable() {
        return shopActive() && current().isWebhooksEnabled();
    }

    private boolean shopActive() {
        return tenants.get(TenantContext.require()).modules().contains(ModuleCode.ECOMMERCE);
    }

    private IntegrationSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(IntegrationSettings::new);
    }
}
