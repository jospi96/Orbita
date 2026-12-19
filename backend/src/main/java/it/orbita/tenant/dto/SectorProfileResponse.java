package it.orbita.tenant.dto;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;

/** Template di settore con i valori proposti ai nuovi saloni. */
public record SectorProfileResponse(
        UUID id,
        Sector sector,
        String displayName,
        @Nullable String description,
        String defaultUiTemplate,
        Set<ModuleCode> defaultModules) {}
