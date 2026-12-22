package it.orbita.identity.entity;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/**
 * Appartenenza di un utente a un tenant, con uno o piu' profili: predefiniti ({@link SystemRole}) o
 * personalizzati ({@link AccessProfile}). Si puo' sospendere senza toccare gli altri tenant dell'utente.
 */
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

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "membership_profile",
            joinColumns = @JoinColumn(name = "membership_id"),
            inverseJoinColumns = @JoinColumn(name = "profile_id"))
    private Set<AccessProfile> profiles = new HashSet<>();

    @Column(nullable = false)
    private boolean active = true;

    protected Membership() {}

    public Membership(UUID userId, Set<SystemRole> roles, Set<AccessProfile> profiles) {
        this.userId = userId;
        replaceAccess(roles, profiles);
    }

    /** Sostituisce i profili, predefiniti e personalizzati: un membro ne ha sempre almeno uno. */
    public final void replaceAccess(Set<SystemRole> newRoles, Set<AccessProfile> newProfiles) {
        if (newRoles.isEmpty() && newProfiles.isEmpty()) {
            throw new DomainValidationException("Indicare almeno un profilo");
        }
        roles.retainAll(newRoles);
        roles.addAll(newRoles);
        profiles.retainAll(newProfiles);
        profiles.addAll(newProfiles);
    }

    public void suspend() {
        active = false;
    }

    public void activate() {
        active = true;
    }

    public Set<Permission> permissions() {
        return Stream.concat(
                        roles.stream().map(SystemRole::permissions),
                        profiles.stream().map(AccessProfile::getPermissions))
                .flatMap(Set::stream)
                .collect(Collectors.toUnmodifiableSet());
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

    public Set<AccessProfile> getProfiles() {
        return Set.copyOf(profiles);
    }

    public boolean isActive() {
        return active;
    }
}
