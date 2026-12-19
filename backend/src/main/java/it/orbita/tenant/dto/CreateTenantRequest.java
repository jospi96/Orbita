package it.orbita.tenant.dto;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;

/** Creazione di un tenant. Senza moduli indicati si attiva l'Agenda. */
public record CreateTenantRequest(
        @NotBlank @Size(max = 200) String name, @NotNull Sector sector, Set<ModuleCode> modules) {

    public Set<ModuleCode> modulesOrDefault() {
        return modules == null || modules.isEmpty() ? Set.of(ModuleCode.AGENDA) : Set.copyOf(modules);
    }
}
