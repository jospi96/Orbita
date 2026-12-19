package it.orbita.tenant.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.dto.UpdateModulesRequest;
import it.orbita.tenant.service.TenantService;

/** API del super admin per i tenant. */
@RestController
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequestMapping(ApiPaths.PLATFORM + "/tenants")
@Tag(name = "Piattaforma - Tenant")
class PlatformTenantController {

    private final TenantService tenants;

    PlatformTenantController(TenantService tenants) {
        this.tenants = tenants;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un tenant e carica il template del suo settore")
    TenantResponse create(@Valid @RequestBody CreateTenantRequest request) {
        return tenants.create(request);
    }

    @GetMapping
    @Operation(summary = "Elenca i tenant")
    List<TenantResponse> list() {
        return tenants.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Dettaglio di un tenant")
    TenantResponse get(@PathVariable UUID id) {
        return tenants.get(id);
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Sospende il tenant: staff e clienti non possono piu' usarlo")
    TenantResponse suspend(@PathVariable UUID id) {
        return tenants.suspend(id);
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Riattiva un tenant sospeso")
    TenantResponse activate(@PathVariable UUID id) {
        return tenants.activate(id);
    }

    @PutMapping("/{id}/modules")
    @Operation(summary = "Sostituisce i moduli attivi del tenant")
    TenantResponse updateModules(@PathVariable UUID id, @Valid @RequestBody UpdateModulesRequest request) {
        return tenants.updateModules(id, request);
    }
}
