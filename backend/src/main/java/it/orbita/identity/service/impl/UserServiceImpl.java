package it.orbita.identity.service.impl;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.identity.dao.MembershipRepository;
import it.orbita.identity.dao.UserAccountRepository;
import it.orbita.identity.dto.CreateUserRequest;
import it.orbita.identity.dto.MemberResponse;
import it.orbita.identity.dto.UpdateRolesRequest;
import it.orbita.identity.entity.Membership;
import it.orbita.identity.entity.UserAccount;
import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.identity.security.PasswordPolicy;
import it.orbita.identity.service.UserService;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantTransactions;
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

    UserServiceImpl(
            UserAccountRepository users,
            MembershipRepository memberships,
            PasswordEncoder passwords,
            TenantService tenants,
            TenantTransactions transactions) {
        this.users = users;
        this.memberships = memberships;
        this.passwords = passwords;
        this.tenants = tenants;
        this.transactions = transactions;
    }

    @Override
    public List<MemberResponse> listMembers() {
        TenantContext.require();
        List<Membership> all = memberships.findAll();
        Map<UUID, UserAccount> accounts =
                users
                        .findByIdInOrderByDisplayNameAsc(
                                all.stream().map(Membership::getUserId).toList())
                        .stream()
                        .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        return all.stream()
                .filter(membership -> accounts.containsKey(membership.getUserId()))
                .map(membership -> toResponse(accounts.get(membership.getUserId()), membership))
                .sorted((a, b) -> a.displayName().compareToIgnoreCase(b.displayName()))
                .toList();
    }

    @Override
    @Transactional
    public MemberResponse addMember(CreateUserRequest request) {
        UUID tenantId = TenantContext.require();
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        UserAccount user = users.findByEmail(email).orElseGet(() -> {
            UserAccount created = new UserAccount(email, request.displayName());
            created.changePassword(passwords.encode(PasswordPolicy.requireStrong(request.password())));
            return users.save(created);
        });
        if (memberships.findByUserIdAndTenantId(user.getId(), tenantId).isPresent()) {
            throw new OrbitaException(IdentityErrorCode.EMAIL_ALREADY_USED, "L'utente fa gia' parte del salone");
        }
        Membership membership = memberships.save(new Membership(user.getId(), request.roles()));
        return toResponse(user, membership);
    }

    @Override
    @Transactional
    public MemberResponse updateRoles(UUID userId, UpdateRolesRequest request) {
        Membership membership = membership(userId);
        membership.replaceRoles(EnumSet.copyOf(request.roles()));
        return toResponse(users.getReferenceById(userId), membership);
    }

    @Override
    @Transactional
    public void removeMember(UUID userId) {
        memberships.delete(membership(userId));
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

    private static MemberResponse toResponse(UserAccount user, Membership membership) {
        return new MemberResponse(
                user.getId(), user.getEmail(), user.getDisplayName(), user.isActive(), membership.getRoles());
    }
}
