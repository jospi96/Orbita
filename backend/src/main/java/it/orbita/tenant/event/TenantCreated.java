package it.orbita.tenant.event;

import java.util.Set;
import java.util.UUID;

import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;

/** Pubblicato alla creazione di un tenant: i moduli lo usano per caricare il template di settore. */
public record TenantCreated(UUID tenantId, Sector sector, Set<ModuleCode> modules) {

    public TenantCreated {
        modules = Set.copyOf(modules);
    }
}
