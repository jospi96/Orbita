package it.crm.tenant;

import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantService {

    private final TenantRepository tenants;
    private final ApplicationEventPublisher events;

    TenantService(TenantRepository tenants, ApplicationEventPublisher events) {
        this.tenants = tenants;
        this.events = events;
    }

    @Transactional
    public Tenant create(String name, Sector sector, Set<ModuleCode> modules) {
        Tenant tenant = tenants.save(new Tenant(name, sector, modules));
        events.publishEvent(new TenantCreated(tenant.getId(), sector, tenant.getModules()));
        return tenant;
    }

    @Transactional(readOnly = true)
    public List<Tenant> findAll() {
        return tenants.findAll();
    }
}
