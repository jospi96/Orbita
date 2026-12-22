package it.orbita.identity.service.impl;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.identity.dao.AccessProfileRepository;
import it.orbita.identity.dao.MembershipRepository;
import it.orbita.identity.dto.ProfileCatalogResponse;
import it.orbita.identity.dto.ProfileRequest;
import it.orbita.identity.dto.ProfileResponse;
import it.orbita.identity.dto.RoleResponse;
import it.orbita.identity.entity.AccessProfile;
import it.orbita.identity.entity.Membership;
import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.service.ProfileService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.model.ModuleCode;

@Service
@Transactional(readOnly = true)
class ProfileServiceImpl implements ProfileService {

    private final AccessProfileRepository profiles;
    private final MembershipRepository memberships;
    private final GrantServiceImpl grants;
    private final ActivityLog activity;

    ProfileServiceImpl(
            AccessProfileRepository profiles,
            MembershipRepository memberships,
            GrantServiceImpl grants,
            ActivityLog activity) {
        this.profiles = profiles;
        this.memberships = memberships;
        this.grants = grants;
        this.activity = activity;
    }

    @Override
    public ProfileCatalogResponse catalog() {
        Set<ModuleCode> modules = grants.activeModules();
        List<Membership> members = memberships.findAll();
        List<RoleResponse> roles = Arrays.stream(SystemRole.values())
                .map(role -> new RoleResponse(
                        role,
                        visible(role.permissions(), modules),
                        members.stream()
                                .filter(member -> member.getRoles().contains(role))
                                .count(),
                        grants.canGrant(role.permissions(), modules)))
                // Un ruolo senza senso per l'azienda resta visibile solo se qualcuno lo ha.
                .filter(role -> role.members() > 0 || role.role().usefulWith(modules))
                .toList();
        return new ProfileCatalogResponse(
                roles,
                profiles.findAllByOrderByNameAsc().stream()
                        .map(profile -> toResponse(profile, members, modules))
                        .toList(),
                grants.grantable());
    }

    @Override
    @Transactional
    public ProfileResponse create(ProfileRequest request) {
        TenantContext.require();
        requireAllowed(request.permissions(), Set.of());
        requireFreeName(request.name(), null);
        AccessProfile profile =
                profiles.save(new AccessProfile(request.name(), request.description(), request.permissions()));
        activity.record("PROFILE_CREATED", "Profilo \"%s\" creato".formatted(profile.getName()));
        return toResponse(profile, List.of(), grants.activeModules());
    }

    @Override
    @Transactional
    public ProfileResponse update(UUID id, ProfileRequest request) {
        AccessProfile profile = find(id);
        requireAllowed(request.permissions(), profile.getPermissions());
        requireFreeName(request.name(), id);
        profile.update(request.name(), request.description(), request.permissions());
        activity.record("PROFILE_UPDATED", "Profilo \"%s\" modificato".formatted(profile.getName()));
        return toResponse(profile, memberships.findAll(), grants.activeModules());
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        AccessProfile profile = find(id);
        grants.requireGrantable(profile.getPermissions());
        if (membersWith(profile, memberships.findAll()) > 0) {
            throw new OrbitaException(
                    IdentityErrorCode.PROFILE_IN_USE,
                    "Il profilo e' assegnato a degli utenti: dai loro un altro profilo prima di eliminarlo");
        }
        profiles.delete(profile);
        activity.record("PROFILE_DELETED", "Profilo \"%s\" eliminato".formatted(profile.getName()));
    }

    private AccessProfile find(UUID id) {
        TenantContext.require();
        return profiles.findById(id).orElseThrow(() -> new ResourceNotFoundException("Profilo", id));
    }

    /** I permessi vecchi e nuovi devono essere tutti concedibili da chi modifica. */
    private void requireAllowed(Set<Permission> requested, Set<Permission> current) {
        Set<Permission> complete = Permission.withImplied(requested);
        Set<ModuleCode> modules = grants.activeModules();
        // Un permesso di un modulo spento resta com'era, ma non si aggiunge.
        boolean unavailable = complete.stream()
                .filter(permission -> !current.contains(permission))
                .anyMatch(permission -> !permission.assignable() || !permission.availableWith(modules));
        if (unavailable) {
            throw new DomainValidationException("Uno dei permessi non e' disponibile per questa azienda");
        }
        grants.requireGrantable(complete);
        grants.requireGrantable(current);
    }

    private void requireFreeName(String name, @Nullable UUID ownId) {
        boolean used = profiles.findAll().stream()
                .anyMatch(
                        other -> !other.getId().equals(ownId) && other.getName().equalsIgnoreCase(name.strip()));
        if (used) {
            throw new OrbitaException(IdentityErrorCode.PROFILE_NAME_USED, "Esiste gia' un profilo con questo nome");
        }
    }

    private ProfileResponse toResponse(AccessProfile profile, List<Membership> members, Set<ModuleCode> modules) {
        return new ProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getDescription(),
                profile.getPermissions(),
                membersWith(profile, members),
                grants.canGrant(profile.getPermissions(), modules));
    }

    private static long membersWith(AccessProfile profile, List<Membership> members) {
        return members.stream()
                .filter(member -> member.getProfiles().contains(profile))
                .count();
    }

    private static Set<Permission> visible(Set<Permission> permissions, Set<ModuleCode> modules) {
        return permissions.stream()
                .filter(Permission::assignable)
                .filter(permission -> permission.availableWith(modules))
                .collect(Collectors.toUnmodifiableSet());
    }
}
