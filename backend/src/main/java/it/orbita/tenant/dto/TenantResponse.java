package it.orbita.tenant.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;

public record TenantResponse(
        UUID id, String name, Sector sector, Set<ModuleCode> modules, boolean active, Instant createdAt) {}
