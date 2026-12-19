package it.orbita.identity.entity;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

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
import it.orbita.identity.model.SystemRole;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Appartenenza di un utente a un tenant, con uno o piu' ruoli. */
@Entity
@Table(name = "membership")
public class Membership extends TenantScopedEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "membership_role", joinColumns = @JoinColumn(name = "membership_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", length = 50)
    private Set<SystemRole> roles = EnumSet.noneOf(SystemRole.class);

    protected Membership() {}

    public Membership(UUID userId, Set<SystemRole> roles) {
        this.userId = userId;
        replaceRoles(roles);
    }

    /** Sostituisce i ruoli: un membro ha sempre almeno un ruolo. */
    public void replaceRoles(Set<SystemRole> newRoles) {
        if (newRoles == null || newRoles.isEmpty()) {
            throw new DomainValidationException("Indicare almeno un ruolo");
        }
        this.roles = EnumSet.copyOf(newRoles);
    }

    public Set<Permission> permissions() {
        return roles.stream().flatMap(r -> r.permissions().stream()).collect(Collectors.toUnmodifiableSet());
    }

    public boolean can(Permission permission) {
        return permissions().contains(permission);
    }

    public UUID getUserId() {
        return userId;
    }

    public Set<SystemRole> getRoles() {
        return Set.copyOf(roles);
    }
}
