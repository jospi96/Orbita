package it.orbita.tenant.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.activity.ActivityRecorded;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.tenant.dao.SectorProfileRepository;
import it.orbita.tenant.dao.TenantRepository;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.SectorProfileResponse;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.dto.UpdateModulesRequest;
import it.orbita.tenant.dto.UpdateSectorProfileRequest;
import it.orbita.tenant.entity.SectorProfile;
import it.orbita.tenant.entity.Tenant;
import it.orbita.tenant.event.TenantCreated;
import it.orbita.tenant.mapper.TenantMapper;
import it.orbita.tenant.model.Sector;
import it.orbita.tenant.service.TenantService;

/** Saloni: creazione, sospensione, moduli attivi e template di settore. Dice al filtro del tenant se un salone e' attivo. */
@Service
@Transactional(readOnly = true)
class TenantServiceImpl implements TenantService, TenantStatus {

    private final TenantRepository tenants;
    private final SectorProfileRepository profiles;
    private final TenantMapper mapper;
    private final ApplicationEventPublisher events;

    TenantServiceImpl(
            TenantRepository tenants,
            SectorProfileRepository profiles,
            TenantMapper mapper,
            ApplicationEventPublisher events) {
        this.tenants = tenants;
        this.profiles = profiles;
        this.mapper = mapper;
        this.events = events;
    }

    @Override
    @Transactional
    public TenantResponse create(CreateTenantRequest request) {
        SectorProfile profile = profile(request.sector());
        Tenant tenant = tenants.save(
                new Tenant(request.name(), request.sector(), request.modulesOr(profile.getDefaultModules())));
        events.publishEvent(new TenantCreated(tenant.getId(), tenant.getSector(), tenant.getModules()));
        events.publishEvent(new ActivityRecorded(
                "TENANT_CREATED",
                "Creato " + tenant.getName() + " (" + profile.getDisplayName() + ")",
                tenant.getId()));
        return mapper.toResponse(tenant);
    }

    @Override
    public List<TenantResponse> findAll() {
        return mapper.toTenantResponses(tenants.findAllByOrderByNameAsc());
    }

    @Override
    public TenantResponse get(UUID id) {
        return mapper.toResponse(tenant(id));
    }

    @Override
    public boolean exists() {
        return tenants.count() > 0;
    }

    @Override
    public boolean isActive(UUID id) {
        return tenants.findById(id).map(Tenant::isActive).orElse(false);
    }

    @Override
    @Transactional
    public TenantResponse suspend(UUID id) {
        Tenant tenant = tenant(id);
        tenant.deactivate();
        events.publishEvent(new ActivityRecorded("TENANT_SUSPENDED", tenant.getName() + " sospeso", id));
        return mapper.toResponse(tenant);
    }

    @Override
    @Transactional
    public TenantResponse activate(UUID id) {
        Tenant tenant = tenant(id);
        tenant.activate();
        events.publishEvent(new ActivityRecorded("TENANT_ACTIVATED", tenant.getName() + " riattivato", id));
        return mapper.toResponse(tenant);
    }

    @Override
    @Transactional
    public TenantResponse updateModules(UUID id, UpdateModulesRequest request) {
        Tenant tenant = tenant(id);
        tenant.replaceModules(request.modules());
        events.publishEvent(new ActivityRecorded(
                "TENANT_MODULES_CHANGED", "Moduli di " + tenant.getName() + ": " + tenant.getModules(), id));
        return mapper.toResponse(tenant);
    }

    @Override
    public List<SectorProfileResponse> sectorProfiles() {
        return mapper.toSectorProfileResponses(profiles.findAllByOrderByDisplayNameAsc());
    }

    @Override
    public SectorProfileResponse sectorProfile(Sector sector) {
        return mapper.toResponse(profile(sector));
    }

    @Override
    @Transactional
    public SectorProfileResponse updateSectorProfile(Sector sector, UpdateSectorProfileRequest request) {
        SectorProfile profile = profile(sector);
        profile.update(
                request.displayName(), request.description(), request.defaultUiTemplate(), request.defaultModules());
        events.publishEvent(new ActivityRecorded(
                "SECTOR_PROFILE_CHANGED", "Template di settore " + profile.getDisplayName() + " modificato", null));
        return mapper.toResponse(profile);
    }

    private Tenant tenant(UUID id) {
        return tenants.findById(id).orElseThrow(() -> new ResourceNotFoundException("Tenant", id));
    }

    private SectorProfile profile(Sector sector) {
        return profiles.findBySector(sector)
                .orElseThrow(() -> new ResourceNotFoundException("Template di settore", sector));
    }
}
