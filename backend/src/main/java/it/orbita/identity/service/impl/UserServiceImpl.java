package it.orbita.identity.service.impl;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.identity.dao.AccessProfileRepository;
import it.orbita.identity.dao.MembershipRepository;
import it.orbita.identity.dao.UserAccountRepository;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.identity.dto.ProfileSummary;
import it.orbita.identity.dto.SetPasswordRequest;
import it.orbita.identity.dto.UpdateMemberRequest;
import it.orbita.identity.entity.AccessProfile;
import it.orbita.identity.entity.Membership;
import it.orbita.identity.entity.UserAccount;
import it.orbita.identity.event.MemberRemoved;
import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.security.PasswordPolicy;
import it.orbita.identity.service.UserService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.shared.util.Strings;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

/** Le appartenenze sono filtrate da Hibernate sul salone corrente; gli account sono globali. */
@Service
@Transactional(readOnly = true)
class UserServiceImpl implements UserService {

    private static final String RESOURCE = "Membro";

    private final UserAccountRepository users;
    private final MembershipRepository memberships;
    private final PasswordEncoder passwords;
    private final TenantService tenants;
    private final TenantTransactions transactions;
    private final AccessProfileRepository profiles;
    private final GrantServiceImpl grants;
    private final SessionServiceImpl sessions;
    private final ActivityLog activity;
    private final ApplicationEventPublisher events;

    UserServiceImpl(
            UserAccountRepository users,
            MembershipRepository memberships,
            PasswordEncoder passwords,
            TenantService tenants,
            TenantTransactions transactions,
            AccessProfileRepository profiles,
            GrantServiceImpl grants,
            SessionServiceImpl sessions,
            ActivityLog activity,
            ApplicationEventPublisher events) {
        this.users = users;
        this.memberships = memberships;
        this.passwords = passwords;
        this.tenants = tenants;
        this.transactions = transactions;
        this.profiles = profiles;
        this.grants = grants;
        this.sessions = sessions;
        this.activity = activity;
        this.events = events;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> adminEmails() {
        TenantContext.require();
        List<UUID> admins = memberships.findAll().stream()
                .filter(membership ->
                        membership.isActive() && membership.getRoles().contains(SystemRole.ADMIN))
                .map(Membership::getUserId)
                .toList();
        return users.findByIdInOrderByDisplayNameAsc(admins).stream()
                .filter(UserAccount::isActive)
                .map(UserAccount::getEmail)
                .toList();
    }

    @Override
    public List<MemberResponse> listMembers() {
        UUID tenantId = TenantContext.require();
        Set<ModuleCode> modules = grants.activeModules();
        List<Membership> all = memberships.findAll();
        List<UUID> userIds = all.stream().map(Membership::getUserId).toList();
        Map<UUID, UserAccount> accounts = users.findByIdInOrderByDisplayNameAsc(userIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        Set<UUID> shared = usersOfOtherTenants(userIds, tenantId);
        return all.stream()
                .filter(membership -> accounts.containsKey(membership.getUserId()))
                .map(membership -> toResponse(
                        accounts.get(membership.getUserId()),
                        membership,
                        shared.contains(membership.getUserId()),
                        modules))
                .sorted((a, b) -> a.displayName().compareToIgnoreCase(b.displayName()))
                .toList();
    }

    @Override
    @Transactional
    public MemberResponse addMember(CreateUserRequest request) {
        UUID tenantId = TenantContext.require();
        Set<AccessProfile> chosen = grantableProfiles(request.roles(), request.profileIds());
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        UserAccount user = users.findByEmail(email).orElseGet(() -> {
            UserAccount created = new UserAccount(email, request.displayName());
            created.updateDetails(email, request.displayName(), request.phone());
            created.changePassword(passwords.encode(PasswordPolicy.requireStrong(request.password())));
            return users.save(created);
        });
        if (memberships.findByUserIdAndTenantId(user.getId(), tenantId).isPresent()) {
            throw new OrbitaException(IdentityErrorCode.EMAIL_ALREADY_USED, "L'utente fa gia' parte dell'azienda");
        }
        Membership membership = memberships.save(new Membership(user.getId(), request.roles(), chosen));
        activity.record("USER_ADDED", "Utente %s aggiunto".formatted(user.getDisplayName()));
        return toResponse(user, membership);
    }

    @Override
    @Transactional
    public MemberResponse updateMember(UUID userId, UpdateMemberRequest request) {
        Membership membership = membership(userId);
        UserAccount user = account(userId);
        boolean sameAccess = membership.getRoles().equals(request.roles())
                && profileIds(membership).equals(request.profileIds());
        if (!sameAccess) {
            requireNotSelf(userId);
        }
        if (!isSelf(userId)) {
            grants.requireGrantable(membership.permissions());
        }
        updateAccount(user, request);
        if (!sameAccess) {
            Set<AccessProfile> chosen = grantableProfiles(request.roles(), request.profileIds());
            if (!request.roles().contains(SystemRole.ADMIN)) {
                requireAnotherAdmin(membership);
            }
            membership.replaceAccess(request.roles(), chosen);
        }
        activity.record("USER_UPDATED", "Utente %s modificato".formatted(user.getDisplayName()));
        return toResponse(user, membership);
    }

    @Override
    @Transactional
    public void setPassword(UUID userId, SetPasswordRequest request) {
        requireNotSelf(userId);
        Membership membership = membership(userId);
        grants.requireGrantable(membership.permissions());
        UserAccount user = account(userId);
        requireOwnAccount(user);
        user.changePassword(passwords.encode(PasswordPolicy.requireStrong(request.password())));
        sessions.revokeAll(userId);
        activity.record("USER_PASSWORD_RESET", "Password di %s reimpostata".formatted(user.getDisplayName()));
    }

    @Override
    @Transactional
    public MemberResponse suspendMember(UUID userId) {
        Membership membership = removable(userId);
        membership.suspend();
        UserAccount user = account(userId);
        activity.record("USER_SUSPENDED", "Accesso di %s sospeso".formatted(user.getDisplayName()));
        return toResponse(user, membership);
    }

    @Override
    @Transactional
    public MemberResponse activateMember(UUID userId) {
        requireNotSelf(userId);
        Membership membership = membership(userId);
        grants.requireGrantable(membership.permissions());
        membership.activate();
        UserAccount user = account(userId);
        activity.record("USER_ACTIVATED", "Accesso di %s riattivato".formatted(user.getDisplayName()));
        return toResponse(user, membership);
    }

    @Override
    @Transactional
    public void removeMember(UUID userId) {
        Membership leaving = removable(userId);
        // Prima della cancellazione: chi ascolta puo' ancora trovare il membro.
        events.publishEvent(new MemberRemoved(TenantContext.require(), userId));
        memberships.delete(leaving);
        activity.record(
                "USER_REMOVED", "Utente %s rimosso".formatted(account(userId).getDisplayName()));
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public MemberResponse addMemberToTenant(UUID tenantId, CreateUserRequest request) {
        tenants.get(tenantId);
        return transactions.inTenant(tenantId, () -> addMember(request));
    }

    @Override
    @Transactional
    public boolean createSuperAdminIfMissing(String email, String password, String displayName) {
        if (users.existsBySuperAdminTrue()) {
            return false;
        }
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        UserAccount admin = users.findByEmail(normalized).orElseGet(() -> new UserAccount(normalized, displayName));
        admin.changePassword(passwords.encode(PasswordPolicy.requireStrong(password)));
        admin.grantSuperAdmin();
        admin.activate();
        users.save(admin);
        return true;
    }

    private Membership membership(UUID userId) {
        return memberships
                .findByUserIdAndTenantId(userId, TenantContext.require())
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, userId));
    }

    /** Membro che chi chiama puo' sospendere o togliere. */
    private Membership removable(UUID userId) {
        requireNotSelf(userId);
        Membership membership = membership(userId);
        grants.requireGrantable(membership.permissions());
        requireAnotherAdmin(membership);
        return membership;
    }

    private UserAccount account(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new ResourceNotFoundException(RESOURCE, userId));
    }

    /** I profili personalizzati indicati, dopo aver controllato che chi chiama li possa dare tutti. */
    private Set<AccessProfile> grantableProfiles(Set<SystemRole> roles, Set<UUID> profileIds) {
        Set<AccessProfile> chosen = new HashSet<>();
        for (UUID id : profileIds) {
            // findById in un altro tenant non trova nulla: il profilo e' per forza di questa azienda.
            chosen.add(profiles.findById(id).orElseThrow(() -> new ResourceNotFoundException("Profilo", id)));
        }
        Set<Permission> permissions = EnumSet.noneOf(Permission.class);
        roles.forEach(role -> permissions.addAll(role.permissions()));
        chosen.forEach(profile -> permissions.addAll(profile.getPermissions()));
        grants.requireGrantable(permissions);
        return chosen;
    }

    private void updateAccount(UserAccount user, UpdateMemberRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        boolean unchanged = user.getEmail().equals(email)
                && user.getDisplayName().equals(request.displayName().strip())
                && Objects.equals(user.getPhone(), Strings.trimToNull(request.phone()));
        if (unchanged) {
            return;
        }
        if (!isSelf(user.getId())) {
            requireOwnAccount(user);
        }
        if (!user.getEmail().equals(email) && users.existsByEmail(email)) {
            throw new OrbitaException(IdentityErrorCode.EMAIL_ALREADY_USED, "L'email e' gia' di un altro account");
        }
        user.updateDetails(email, request.displayName(), request.phone());
    }

    /**
     * L'account e' globale: se vale anche in altre aziende, o e' di un super admin, cambiarne email o
     * password da qui darebbe accesso a dati di altri.
     */
    private void requireOwnAccount(UserAccount user) {
        if (user.isSuperAdmin()
                || !usersOfOtherTenants(List.of(user.getId()), TenantContext.require())
                        .isEmpty()) {
            throw new OrbitaException(
                    IdentityErrorCode.ACCOUNT_SHARED,
                    "L'account lavora anche in altre aziende: i suoi dati li cambia l'utente o il super admin");
        }
    }

    private Set<UUID> usersOfOtherTenants(Collection<UUID> userIds, UUID tenantId) {
        if (userIds.isEmpty()) {
            return Set.of();
        }
        return transactions.acrossTenants(() -> memberships.findByUserIdInAndTenantIdNot(userIds, tenantId).stream()
                .map(Membership::getUserId)
                .collect(Collectors.toSet()));
    }

    /** Un'azienda che ha amministratori attivi non puo' restare senza. */
    private void requireAnotherAdmin(Membership leaving) {
        if (!isActiveAdmin(leaving)) {
            return;
        }
        boolean another =
                memberships.findAll().stream().anyMatch(other -> !other.equals(leaving) && isActiveAdmin(other));
        if (!another) {
            throw new OrbitaException(
                    IdentityErrorCode.LAST_ADMIN, "E' l'unico amministratore attivo: nominane prima un altro");
        }
    }

    private static boolean isActiveAdmin(Membership membership) {
        return membership.isActive() && membership.getRoles().contains(SystemRole.ADMIN);
    }

    private static boolean isSelf(UUID userId) {
        return CurrentUser.id().filter(userId::equals).isPresent();
    }

    private static void requireNotSelf(UUID userId) {
        if (isSelf(userId)) {
            throw new OrbitaException(
                    IdentityErrorCode.SELF_CHANGE, "Non puoi cambiare da solo i tuoi profili o il tuo accesso");
        }
    }

    private static Set<UUID> profileIds(Membership membership) {
        return membership.getProfiles().stream().map(AccessProfile::getId).collect(Collectors.toSet());
    }

    private MemberResponse toResponse(UserAccount user, Membership membership) {
        boolean shared = !usersOfOtherTenants(List.of(user.getId()), TenantContext.require())
                .isEmpty();
        return toResponse(user, membership, shared, grants.activeModules());
    }

    private MemberResponse toResponse(
            UserAccount user, Membership membership, boolean shared, Set<ModuleCode> modules) {
        return new MemberResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getPhone(),
                user.isActive() && membership.isActive(),
                membership.getRoles(),
                membership.getProfiles().stream()
                        .map(profile -> new ProfileSummary(profile.getId(), profile.getName()))
                        .sorted(Comparator.comparing(ProfileSummary::name, String.CASE_INSENSITIVE_ORDER))
                        .toList(),
                !shared && !user.isSuperAdmin(),
                !isSelf(user.getId()) && grants.canGrant(membership.permissions(), modules));
    }
}
