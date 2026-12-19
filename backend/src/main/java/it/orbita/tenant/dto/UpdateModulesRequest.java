package it.orbita.tenant.dto;

import java.util.Set;

import jakarta.validation.constraints.NotEmpty;

import it.orbita.tenant.model.ModuleCode;

/** Nuovo elenco dei moduli attivi di un salone. */
public record UpdateModulesRequest(@NotEmpty Set<ModuleCode> modules) {}
