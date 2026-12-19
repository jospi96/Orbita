package it.crm.tenant;

import java.util.Set;
import java.util.UUID;

/** Evento pubblicato alla creazione di un tenant: i moduli lo usano per caricare il template di settore. */
public record TenantCreated(UUID tenantId, Sector sector, Set<ModuleCode> modules) {
}
