package it.orbita.identity.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import it.orbita.identity.dao.MembershipRepository;
import it.orbita.identity.dao.UserAccountRepository;
import it.orbita.identity.dto.CreateSuperAdminRequest;
import it.orbita.identity.dto.PlatformUserAccess;
import it.orbita.identity.dto.PlatformUserPageResponse;
import it.orbita.identity.dto.PlatformUserResponse;
import it.orbita.identity.dto.SetPasswordRequest;
import it.orbita.identity.dto.UpdateAccountRequest;
import it.orbita.identity.entity.AccessProfile;
import it.orbita.identity.entity.Membership;
import it.orbita.identity.entity.UserAccount;
import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.identity.security.PasswordPolicy;
import it.orbita.identity.service.PlatformUserService;
import it.orbita.shared.activity.ActivityRecorded;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.tenant.dto.TenantResponse;
import it.orbita.tenant.service.TenantService;

/** Ogni metodo lavora senza filtro sul tenant, anche se il super admin ha scelto un'azienda. */
@Service
class PlatformUserServiceImpl implements PlatformUserService {

    private static final int MAX_SIZE = 200;

    private final UserAccountRepository users;
    private final MembershipRepository memberships;
    private final PasswordEncoder passwords;
    private final TenantService tenants;
    private final TenantTransactions transactions;
    private final SessionServiceImpl sessions;
    private final ApplicationEventPublisher events;

    PlatformUserServiceImpl(
            UserAccountRepository users,
            MembershipRepository memberships,
            PasswordEncoder passwords,
            TenantService tenants,
            TenantTransactions transactions,
            SessionServiceImpl sessions,
            ApplicationEventPublisher events) {
        this.users = users;
        this.memberships = memberships;
        this.passwords = passwords;
        this.tenants = tenants;
        this.transactions = transactions;
        this.sessions = sessions;
        this.events = events;
    }

    @Override
    public PlatformUserPageResponse search(String query, int page, int size) {
        PageRequest request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_SIZE));
        String text = query.strip()
                .toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
        return transactions.acrossTenants(() -> {
            Page<UserAccount> found = users.search("%" + text + "%", request);
            return new PlatformUserPageResponse(
                    toResponses(found.getContent()),
                    found.getTotalElements(),
                    request.getPageNumber(),
                    request.getPageSize());
        });
    }

    @Override
    public PlatformUserResponse createSuperAdmin(CreateSuperAdminRequest request) {
        return transactions.acrossTenants(() -> {
            requireFreeEmail(request.email());
            UserAccount admin = new UserAccount(request.email(), request.displayName());
            admin.changePassword(passwords.encode(PasswordPolicy.requireStrong(request.password())));
            admin.grantSuperAdmin();
            users.save(admin);
            record("SUPER_ADMIN_CREATED", "Super admin %s creato".formatted(admin.getDisplayName()));
            return toResponse(admin);
        });
    }

    @Override
    public PlatformUserResponse update(UUID id, UpdateAccountRequest request) {
        return onAccount(id, user -> {
            if (!user.getEmail().equals(normalized(request.email()))) {
                requireFreeEmail(request.email());
            }
            user.updateDetails(request.email().strip(), request.displayName(), request.phone());
            record("USER_UPDATED", "Account di %s modificato".formatted(user.getDisplayName()));
        });
    }

    @Override
    public void setPassword(UUID id, SetPasswordRequest request) {
        requireNotSelf(id);
        onAccount(id, user -> {
            user.changePassword(passwords.encode(PasswordPolicy.requireStrong(request.password())));
            sessions.revokeAll(id);
            record("USER_PASSWORD_RESET", "Password di %s reimpostata".formatted(user.getDisplayName()));
        });
    }

    @Override
    public PlatformUserResponse suspend(UUID id) {
        // Chi e' collegato resta attivo: cosi' la piattaforma ha sempre almeno un super admin.
        requireNotSelf(id);
        return onAccount(id, user -> {
            user.deactivate();
            sessions.revokeAll(id);
            record("USER_SUSPENDED", "Account di %s disattivato".formatted(user.getDisplayName()));
        });
    }

    @Override
    public PlatformUserResponse activate(UUID id) {
        return onAccount(id, user -> {
            user.activate();
            record("USER_ACTIVATED", "Account di %s riattivato".formatted(user.getDisplayName()));
        });
    }

    private PlatformUserResponse onAccount(UUID id, Consumer<UserAccount> change) {
        return transactions.acrossTenants(() -> {
            UserAccount user = users.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utente", id));
            change.accept(user);
            return toResponse(user);
        });
    }

    private void requireFreeEmail(String email) {
        if (users.existsByEmail(normalized(email))) {
            throw new OrbitaException(IdentityErrorCode.EMAIL_ALREADY_USED, "L'email e' gia' di un altro account");
        }
    }

    private static void requireNotSelf(UUID id) {
        if (CurrentUser.id().filter(id::equals).isPresent()) {
            throw new OrbitaException(
                    IdentityErrorCode.SELF_CHANGE,
                    "Sul proprio account si cambia solo la password, dalla pagina Il mio account");
        }
    }

    private void record(String action, String summary) {
        events.publishEvent(new ActivityRecorded(action, summary, null));
    }

    private PlatformUserResponse toResponse(UserAccount user) {
        return toResponses(List.of(user)).getFirst();
    }

    private List<PlatformUserResponse> toResponses(List<UserAccount> accounts) {
        Map<UUID, String> names =
                tenants.findAll().stream().collect(Collectors.toMap(TenantResponse::id, TenantResponse::name));
        Map<UUID, List<Membership>> byUser =
                memberships
                        .findByUserIdIn(
                                accounts.stream().map(UserAccount::getId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(Membership::getUserId));
        return accounts.stream()
                .map(user -> new PlatformUserResponse(
                        user.getId(),
                        user.getEmail(),
                        user.getDisplayName(),
                        user.getPhone(),
                        user.isActive(),
                        user.isSuperAdmin(),
                        byUser.getOrDefault(user.getId(), List.of()).stream()
                                .map(membership -> access(membership, names))
                                .sorted(Comparator.comparing(
                                        PlatformUserAccess::tenantName, String.CASE_INSENSITIVE_ORDER))
                                .toList()))
                .toList();
    }

    private static PlatformUserAccess access(Membership membership, Map<UUID, String> names) {
        return new PlatformUserAccess(
                membership.getTenantId(),
                names.getOrDefault(membership.getTenantId(), ""),
                membership.isActive(),
                membership.getRoles(),
                membership.getProfiles().stream()
                        .map(AccessProfile::getName)
                        .sorted(String.CASE_INSENSITIVE_ORDER)
                        .toList());
    }

    private static String normalized(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
