package it.orbita.identity.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import it.orbita.identity.dao.MembershipRepository;
import it.orbita.identity.dao.RefreshTokenRepository;
import it.orbita.identity.dao.UserAccountRepository;
import it.orbita.identity.dto.ChangePasswordRequest;
import it.orbita.identity.dto.CurrentUserResponse;
import it.orbita.identity.dto.LoginRequest;
import it.orbita.identity.dto.TenantMembershipResponse;
import it.orbita.identity.dto.TokenResponse;
import it.orbita.identity.entity.Membership;
import it.orbita.identity.entity.RefreshToken;
import it.orbita.identity.entity.UserAccount;
import it.orbita.identity.exception.IdentityErrorCode;
import it.orbita.identity.model.Permission;
import it.orbita.identity.model.SystemRole;
import it.orbita.identity.security.PasswordPolicy;
import it.orbita.identity.security.TokenIssuer;
import it.orbita.identity.service.AuthService;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

/**
 * Login, rinnovo e logout. Ogni metodo apre la propria transazione senza filtro sul tenant, perche'
 * deve vedere le appartenenze dell'utente in tutti i saloni.
 */
@Service
class AuthServiceImpl implements AuthService {

    private static final String BEARER = "Bearer";

    private final UserAccountRepository users;
    private final MembershipRepository memberships;
    private final RefreshTokenRepository refreshTokens;
    private final TokenIssuer tokens;
    private final PasswordEncoder passwords;
    private final TenantService tenants;
    private final TenantTransactions transactions;
    private final Clock clock;
    private final LoginThrottleServiceImpl throttle;
    private final SessionServiceImpl sessions;

    /** Hash di una password qualsiasi: il login costa uguale anche se l'email non esiste. */
    private final String dummyHash;

    AuthServiceImpl(
            UserAccountRepository users,
            MembershipRepository memberships,
            RefreshTokenRepository refreshTokens,
            TokenIssuer tokens,
            PasswordEncoder passwords,
            TenantService tenants,
            TenantTransactions transactions,
            Clock clock,
            LoginThrottleServiceImpl throttle,
            SessionServiceImpl sessions) {
        this.users = users;
        this.memberships = memberships;
        this.refreshTokens = refreshTokens;
        this.tokens = tokens;
        this.passwords = passwords;
        this.tenants = tenants;
        this.transactions = transactions;
        this.clock = clock;
        this.throttle = throttle;
        this.sessions = sessions;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Override
    public TokenResponse login(LoginRequest request, String clientIp) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        throttle.check(email, clientIp);
        return transactions.acrossTenants(() -> {
            UserAccount user =
                    users.findByEmail(email).filter(UserAccount::isActive).orElse(null);
            String hash = user == null || user.getPasswordHash() == null ? dummyHash : user.getPasswordHash();
            boolean matches = passwords.matches(request.password(), hash);
            if (user == null || user.getPasswordHash() == null || !matches) {
                throttle.failed(email, clientIp);
                throw new OrbitaException(IdentityErrorCode.INVALID_CREDENTIALS, "Email o password non corretti");
            }
            throttle.succeeded(email);
            return issue(user, chooseTenant(user, request.tenantId()));
        });
    }

    @Override
    public TokenResponse refresh(String refreshToken) {
        rejectReuse(refreshToken);
        return transactions.acrossTenants(() -> {
            RefreshToken current = consume(refreshToken);
            UserAccount user = activeUser(current.getUserId());
            return issue(user, chooseTenant(user, current.getTenantId()));
        });
    }

    @Override
    public TokenResponse switchTenant(String refreshToken, UUID tenantId) {
        rejectReuse(refreshToken);
        return transactions.acrossTenants(() -> {
            RefreshToken current = consume(refreshToken);
            UserAccount user = activeUser(current.getUserId());
            return issue(user, chooseTenant(user, tenantId));
        });
    }

    @Override
    public void logout(String refreshToken) {
        // Il token si cancella invece di revocarlo: un token revocato che torna indietro conta come
        // riuso e chiuderebbe le sessioni dell'utente anche sugli altri dispositivi.
        transactions.acrossTenants(() -> {
            refreshTokens.findByTokenHash(TokenIssuer.hash(refreshToken)).ifPresent(refreshTokens::delete);
            return null;
        });
    }

    @Override
    public TokenResponse changePassword(UUID userId, UUID tenantId, ChangePasswordRequest request, String clientIp) {
        return transactions.acrossTenants(() -> {
            UserAccount user = activeUser(userId);
            throttle.check(user.getEmail(), clientIp);
            if (user.getPasswordHash() == null
                    || !passwords.matches(request.currentPassword(), user.getPasswordHash())) {
                throttle.failed(user.getEmail(), clientIp);
                throw new OrbitaException(
                        IdentityErrorCode.WRONG_CURRENT_PASSWORD, "La password attuale non e' corretta");
            }
            throttle.succeeded(user.getEmail());
            user.changePassword(passwords.encode(PasswordPolicy.requireStrong(request.newPassword())));
            sessions.revokeAll(userId);
            return issue(user, chooseTenant(user, tenantId));
        });
    }

    @Override
    public CurrentUserResponse me(UUID userId, UUID tenantId) {
        return transactions.acrossTenants(() -> profile(activeUser(userId), tenantId));
    }

    /**
     * Un refresh token gia' usato vuol dire che qualcuno lo sta riusando (token rubato o copiato):
     * si revocano tutti i token dell'utente, in una transazione propria che resta anche se poi la
     * richiesta fallisce, e si chiede un nuovo login.
     */
    private void rejectReuse(String refreshToken) {
        boolean reused = transactions.acrossTenants(() -> refreshTokens
                .findByTokenHash(TokenIssuer.hash(refreshToken))
                .filter(token -> token.getRevokedAt() != null)
                .map(token -> {
                    sessions.revokeAll(token.getUserId());
                    return true;
                })
                .orElse(false));
        if (reused) {
            throw invalidRefreshToken();
        }
    }

    private RefreshToken consume(String refreshToken) {
        Instant now = clock.instant();
        RefreshToken token = refreshTokens
                .findByTokenHash(TokenIssuer.hash(refreshToken))
                .filter(candidate -> candidate.isUsable(now))
                .orElseThrow(AuthServiceImpl::invalidRefreshToken);
        token.revoke(now);
        return token;
    }

    private UUID chooseTenant(UserAccount user, UUID requested) {
        if (user.isSuperAdmin()) {
            if (requested != null) {
                tenants.get(requested);
            }
            return requested;
        }
        List<Membership> all = activeMemberships(user);
        if (requested != null) {
            return all.stream()
                    .map(Membership::getTenantId)
                    .filter(requested::equals)
                    .findFirst()
                    .orElseThrow(() ->
                            new OrbitaException(IdentityErrorCode.NOT_A_MEMBER, "Non fai parte di questo salone"));
        }
        return all.stream()
                .min(Comparator.comparing(Membership::getCreatedAt))
                .map(Membership::getTenantId)
                .orElseThrow(() ->
                        new OrbitaException(IdentityErrorCode.NOT_A_MEMBER, "L'account non fa parte di nessun salone"));
    }

    private TokenResponse issue(UserAccount user, UUID tenantId) {
        CurrentUserResponse profile = profile(user, tenantId);
        TokenIssuer.Issued issued = tokens.issue(user, tenantId, profile.roles(), profile.permissions());
        refreshTokens.save(
                new RefreshToken(user.getId(), tenantId, issued.refreshTokenHash(), issued.refreshTokenExpiresAt()));
        return new TokenResponse(
                issued.accessToken(), issued.refreshToken(), BEARER, issued.expiresInSeconds(), profile);
    }

    private CurrentUserResponse profile(UserAccount user, UUID tenantId) {
        List<Membership> all = activeMemberships(user);
        Set<SystemRole> roles = EnumSet.noneOf(SystemRole.class);
        Set<Permission> permissions = EnumSet.noneOf(Permission.class);
        if (user.isSuperAdmin()) {
            permissions.addAll(EnumSet.allOf(Permission.class));
        }
        all.stream()
                .filter(membership -> membership.getTenantId().equals(tenantId))
                .findFirst()
                .ifPresent(membership -> {
                    roles.addAll(membership.getRoles());
                    permissions.addAll(membership.permissions());
                    // Lo staff riceve solo i permessi dei moduli attivi nella sua azienda.
                    Set<ModuleCode> modules = tenants.get(tenantId).modules();
                    permissions.removeIf(permission -> !permission.availableWith(modules));
                });
        List<TenantMembershipResponse> tenantsOfUser = all.stream()
                .sorted(Comparator.comparing(Membership::getCreatedAt))
                .map(membership -> new TenantMembershipResponse(membership.getTenantId(), membership.getRoles()))
                .toList();
        return new CurrentUserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.isSuperAdmin(),
                tenantId,
                roles,
                permissions,
                tenantsOfUser);
    }

    /** Le aziende in cui l'utente puo' entrare: un accesso sospeso conta come assente. */
    private List<Membership> activeMemberships(UserAccount user) {
        return memberships.findByUserId(user.getId()).stream()
                .filter(Membership::isActive)
                .toList();
    }

    private UserAccount activeUser(UUID userId) {
        return users.findById(userId).filter(UserAccount::isActive).orElseThrow(AuthServiceImpl::invalidRefreshToken);
    }

    private static OrbitaException invalidRefreshToken() {
        return new OrbitaException(IdentityErrorCode.INVALID_REFRESH_TOKEN, "Sessione scaduta: accedere di nuovo");
    }
}
