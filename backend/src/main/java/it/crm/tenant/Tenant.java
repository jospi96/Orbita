package it.crm.tenant;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** Azienda cliente della piattaforma. Non e' tenant-scoped: la gestisce il Super Admin. */
@Entity
@Table(name = "tenant")
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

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

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Tenant() {
    }

    public Tenant(String name, Sector sector, Set<ModuleCode> modules) {
        this.name = name;
        this.sector = sector;
        this.modules = modules.isEmpty() ? EnumSet.noneOf(ModuleCode.class) : EnumSet.copyOf(modules);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public boolean hasModule(ModuleCode module) {
        return modules.contains(module);
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public Sector getSector() { return sector; }
    public boolean isActive() { return active; }
    public Set<ModuleCode> getModules() { return Set.copyOf(modules); }
    public Instant getCreatedAt() { return createdAt; }
}
