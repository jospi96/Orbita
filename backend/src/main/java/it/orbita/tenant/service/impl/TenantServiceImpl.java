package it.orbita.tenant.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.tenant.dao.TenantRepository;
import it.orbita.tenant.dto.CreateTenantRequest;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.entity.Tenant;
import it.orbita.tenant.event.TenantCreated;
import it.orbita.tenant.mapper.TenantMapper;
import it.orbita.tenant.service.TenantService;

@Service
@Transactional(readOnly = true)
class TenantServiceImpl implements TenantService {

    private final TenantRepository tenants;
    private final TenantMapper mapper;
    private final ApplicationEventPublisher events;

    TenantServiceImpl(TenantRepository tenants, TenantMapper mapper, ApplicationEventPublisher events) {
        this.tenants = tenants;
        this.mapper = mapper;
        this.events = events;
    }

    @Override
    @Transactional
    public TenantResponse create(CreateTenantRequest request) {
        Tenant tenant = tenants.save(new Tenant(request.name(), request.sector(), request.modulesOrDefault()));
        events.publishEvent(new TenantCreated(tenant.getId(), tenant.getSector(), tenant.getModules()));
        return mapper.toResponse(tenant);
    }

    @Override
    public List<TenantResponse> findAll() {
        return mapper.toTenantResponses(tenants.findAllByOrderByNameAsc());
    }

    @Override
    public TenantResponse get(UUID id) {
        return tenants.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant", id));
    }

    @Override
    public boolean exists() {
        return tenants.count() > 0;
    }
}
