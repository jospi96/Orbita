package it.orbita.tenant.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import it.orbita.shared.web.ApiPaths;
import it.orbita.tenant.dto.SectorProfileResponse;
import it.orbita.tenant.dto.UpdateSectorProfileRequest;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

/** Template di settore (super admin): moduli e template grafico proposti ai nuovi saloni. */
@RestController
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequestMapping(ApiPaths.ADMIN + "/sectors")
@Tag(name = "Impostazioni - Settori")
class SectorProfileController {

    private final TenantService tenants;

    SectorProfileController(TenantService tenants) {
        this.tenants = tenants;
    }

    @GetMapping
    @Operation(summary = "Elenca i template di settore")
    List<SectorProfileResponse> list() {
        return tenants.sectorProfiles();
    }

    @PutMapping("/{sector}")
    @Operation(summary = "Modifica un template di settore")
    SectorProfileResponse update(@PathVariable Sector sector, @Valid @RequestBody UpdateSectorProfileRequest request) {
        return tenants.updateSectorProfile(sector, request);
    }
}
