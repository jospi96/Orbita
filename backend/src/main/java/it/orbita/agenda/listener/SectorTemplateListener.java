package it.orbita.agenda.listener;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import it.orbita.agenda.service.SectorTemplateService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.event.TenantCreated;
import it.orbita.tenant.model.ModuleCode;

/** Alla creazione di un tenant con il modulo Agenda carica il template del suo settore (UC-12). */
@Component
class SectorTemplateListener {

    private final SectorTemplateService templates;

    SectorTemplateListener(SectorTemplateService templates) {
        this.templates = templates;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(TenantCreated event) {
        if (event.modules().contains(ModuleCode.AGENDA)) {
            TenantContext.runAs(event.tenantId(), () -> templates.apply(event.sector()));
        }
    }
}
