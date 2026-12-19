package it.crm.agenda;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import it.crm.agenda.catalog.SectorTemplates;
import it.crm.shared.tenancy.TenantContext;
import it.crm.tenant.ModuleCode;
import it.crm.tenant.TenantCreated;

/** Alla creazione di un tenant con il modulo Agenda, carica il template del suo settore (UC-12). */
@Component
class SectorTemplateListener {

    private final SectorTemplates templates;

    SectorTemplateListener(SectorTemplates templates) {
        this.templates = templates;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void on(TenantCreated event) {
        if (!event.modules().contains(ModuleCode.AGENDA)) {
            return;
        }
        Optional<UUID> previous = TenantContext.current();
        TenantContext.set(event.tenantId());
        try {
            templates.apply(event.sector());
        } finally {
            previous.ifPresentOrElse(TenantContext::set, TenantContext::clear);
        }
    }
}
