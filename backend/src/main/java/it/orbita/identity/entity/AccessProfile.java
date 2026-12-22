package it.orbita.identity.entity;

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

import it.orbita.identity.model.Permission;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/** Profilo personalizzato di un'azienda: un nome e un insieme di permessi da dare agli utenti. */
@Entity
@Table(name = "access_profile")
public class AccessProfile extends TenantScopedEntity {

    @Column(nullable = false, length = 80)
    private String name;

    @Column(length = 300)
    private String description;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "access_profile_permission", joinColumns = @JoinColumn(name = "profile_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "permission", length = 50)
    private Set<Permission> permissions = EnumSet.noneOf(Permission.class);

    protected AccessProfile() {}

    public AccessProfile(String name, String description, Set<Permission> permissions) {
        update(name, description, permissions);
    }

    public final void update(String newName, String newDescription, Set<Permission> newPermissions) {
        if (newPermissions == null || newPermissions.isEmpty()) {
            throw new DomainValidationException("Indicare almeno un permesso");
        }
        name = Strings.requireText(newName, "Nome del profilo");
        description = Strings.trimToNull(newDescription);
        Set<Permission> complete = Permission.withImplied(newPermissions);
        permissions.retainAll(complete);
        permissions.addAll(complete);
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Set<Permission> getPermissions() {
        return Set.copyOf(permissions);
    }
}
