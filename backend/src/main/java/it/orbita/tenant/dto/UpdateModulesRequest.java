package it.orbita.tenant.dto;

import java.util.Set;

import jakarta.validation.constraints.NotEmpty;

import it.orbita.tenant.model.ModuleCode;

public record UpdateModulesRequest(@NotEmpty Set<ModuleCode> modules) {}
