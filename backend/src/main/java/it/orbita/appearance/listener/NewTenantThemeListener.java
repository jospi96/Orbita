package it.orbita.appearance.listener;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import it.orbita.appearance.model.UiTemplate;
import it.orbita.appearance.service.AppearanceService;
import it.orbita.tenant.event.TenantCreated;
import it.orbita.tenant.service.TenantService;

/** Un salone nuovo riceve il template grafico proposto dal suo template di settore. */
@Component
class NewTenantThemeListener {

    private final AppearanceService appearance;
    private final TenantService tenants;

    NewTenantThemeListener(AppearanceService appearance, TenantService tenants) {
        this.appearance = appearance;
        this.tenants = tenants;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(TenantCreated event) {
        String template = tenants.sectorProfile(event.sector()).defaultUiTemplate();
        appearance.createForNewTenant(event.tenantId(), UiTemplate.valueOf(template));
    }
}
