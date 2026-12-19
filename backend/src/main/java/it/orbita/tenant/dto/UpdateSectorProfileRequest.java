package it.orbita.tenant.dto;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import it.orbita.tenant.model.ModuleCode;

/** Modifica di un template di settore. Il template grafico e' un codice del registro dei template. */
public record UpdateSectorProfileRequest(
        @NotBlank @Size(max = 100) String displayName,
        @Size(max = 500) String description,
        @NotBlank @Size(max = 50) String defaultUiTemplate,
        @NotEmpty Set<ModuleCode> defaultModules) {}
