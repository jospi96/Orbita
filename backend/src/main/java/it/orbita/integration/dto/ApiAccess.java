package it.orbita.integration.dto;

import java.util.Set;
import java.util.UUID;

import it.orbita.integration.model.ApiScope;

/** Chi sta chiamando l'API pubblica. */
public record ApiAccess(UUID tenantId, UUID keyId, String name, Set<ApiScope> scopes) {}
