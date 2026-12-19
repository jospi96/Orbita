package it.orbita.tenant.service;

import java.util.List;
import java.util.UUID;

import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.SectorProfileResponse;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.dto.UpdateModulesRequest;
import it.orbita.tenant.dto.UpdateSectorProfileRequest;
import it.orbita.tenant.model.Sector;

/** Gestione dei tenant della piattaforma (Super Admin). */
public interface TenantService {

    /** Crea il tenant e pubblica {@link it.orbita.tenant.event.TenantCreated}. */
    TenantResponse create(CreateTenantRequest request);

    List<TenantResponse> findAll();

    TenantResponse get(UUID id);

    boolean exists();

    TenantResponse suspend(UUID id);

    TenantResponse activate(UUID id);

    TenantResponse updateModules(UUID id, UpdateModulesRequest request);

    List<SectorProfileResponse> sectorProfiles();

    SectorProfileResponse sectorProfile(Sector sector);

    SectorProfileResponse updateSectorProfile(Sector sector, UpdateSectorProfileRequest request);
}
