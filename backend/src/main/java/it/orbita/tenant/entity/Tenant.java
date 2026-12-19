package it.orbita.tenant.entity;

import java.util.EnumSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import it.orbita.shared.entity.BaseEntity;
import it.orbita.shared.util.Strings;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.model.Sector;

/** Azienda cliente della piattaforma. Non e' tenant-scoped: la gestisce il Super Admin. */
@Entity
@Table(name = "tenant")
public class Tenant extends BaseEntity {

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Sector sector;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "tenant_module", joinColumns = @JoinColumn(name = "tenant_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "module_code", length = 50)
    private Set<ModuleCode> modules = EnumSet.noneOf(ModuleCode.class);

    protected Tenant() {}

    public Tenant(String name, Sector sector, Set<ModuleCode> modules) {
        this.name = Strings.requireText(name, "Nome del tenant");
        this.sector = sector;
        this.modules = modules.isEmpty() ? EnumSet.noneOf(ModuleCode.class) : EnumSet.copyOf(modules);
    }

    public boolean hasModule(ModuleCode module) {
        return modules.contains(module);
    }

    public void deactivate() {
        active = false;
    }

    public void activate() {
        active = true;
    }

    public void replaceModules(Set<ModuleCode> newModules) {
        modules.clear();
        modules.addAll(newModules);
    }

    public String getName() {
        return name;
    }

    public Sector getSector() {
        return sector;
    }

    public boolean isActive() {
        return active;
    }

    public Set<ModuleCode> getModules() {
        return Set.copyOf(modules);
    }
}
