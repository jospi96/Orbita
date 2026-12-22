package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.ShopAccountRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dto.AccountOrderResponse;
import it.orbita.ecommerce.dto.ShopAccountLoginRequest;
import it.orbita.ecommerce.dto.ShopAccountRegisterRequest;
import it.orbita.ecommerce.dto.ShopAccountResponse;
import it.orbita.ecommerce.dto.ShopAccountSessionResponse;
import it.orbita.ecommerce.dto.ShopAccountUpdateRequest;
import it.orbita.ecommerce.dto.ShopGoogleLoginRequest;
import it.orbita.ecommerce.dto.ShopPasswordChangeRequest;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.ShopAccount;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.AccountTokenPurpose;
import it.orbita.ecommerce.service.ShopAccountService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.security.AttemptLimiter;
import it.orbita.shared.security.SecurityProperties;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.Strings;

/** Account dei clienti: registrazione, accesso con password o Google, ordini e recupero della password. */
@Service
@Transactional(readOnly = true)
class ShopAccountServiceImpl implements ShopAccountService {

    private static final int MAX_ORDERS = 100;

    private final ShopAccountRepository accounts;
    private final ShopAccountTokenServiceImpl tokens;
    private final ShopSettingsRepository settings;
    private final ShopSupportServiceImpl support;
    private final ShopCartServiceImpl carts;
    private final ShopOrderRepository orders;
    private final OrderViewServiceImpl views;
    private final GoogleIdentityServiceImpl google;
    private final ShopMessageServiceImpl messages;
    private final PasswordEncoder passwords;
    private final AttemptLimiter attempts;
    private final SecurityProperties.Login limits;

    /** Hash di una password qualsiasi: il login costa uguale anche se l'email non esiste. */
    private final String dummyHash;

    @SuppressWarnings("java:S107") // l'account tocca carrello, ordini, email e accesso con Google
    ShopAccountServiceImpl(
            ShopAccountRepository accounts,
            ShopAccountTokenServiceImpl tokens,
            ShopSettingsRepository settings,
            ShopSupportServiceImpl support,
            ShopCartServiceImpl carts,
            ShopOrderRepository orders,
            OrderViewServiceImpl views,
            GoogleIdentityServiceImpl google,
            ShopMessageServiceImpl messages,
            PasswordEncoder passwords,
            SecurityProperties security,
            Clock clock) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.settings = settings;
        this.support = support;
        this.carts = carts;
        this.orders = orders;
        this.views = views;
        this.google = google;
        this.messages = messages;
        this.passwords = passwords;
        this.limits = security.login();
        this.attempts = new AttemptLimiter(limits.window(), clock);
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public ShopAccountSessionResponse register(String domain, ShopAccountRegisterRequest request, String clientIp) {
        Storefront storefront = support.storefront(domain);
        requireEnabled();
        limit("signup-ip:" + clientIp, limits.maxFailuresPerIp());
        attempts.record("signup-ip:" + clientIp);
        String email = normalize(request.email());
        if (accounts.findByEmail(email).isPresent()) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.ACCOUNT_EXISTS, "C'e' gia' un account con questa email: accedi");
        }
        ShopAccount account =
                new ShopAccount(email, request.firstName(), request.lastName(), Strings.trimToNull(request.phone()));
        account.changePassword(passwords.encode(request.password()));
        accounts.save(account);
        sendVerification(account, storefront);
        return open(account, storefront, request.cartToken());
    }

    @Override
    @Transactional
    public ShopAccountSessionResponse login(String domain, ShopAccountLoginRequest request, String clientIp) {
        Storefront storefront = support.storefront(domain);
        requireEnabled();
        String email = normalize(request.email());
        String emailKey = "login:" + TenantContext.require() + ":" + email;
        String ipKey = "login-ip:" + clientIp;
        limit(emailKey, limits.maxFailuresPerEmail());
        limit(ipKey, limits.maxFailuresPerIp());
        ShopAccount account = accounts.findByEmail(email).orElse(null);
        String hash = account == null || account.getPasswordHash() == null ? dummyHash : account.getPasswordHash();
        boolean matches = passwords.matches(request.password(), hash);
        if (account == null || account.getPasswordHash() == null || !matches) {
            attempts.record(emailKey);
            attempts.record(ipKey);
            throw new OrbitaException(EcommerceErrorCode.ACCOUNT_LOGIN_FAILED, "Email o password non corretti");
        }
        attempts.clear(emailKey);
        return open(account, storefront, request.cartToken());
    }

    @Override
    @Transactional
    public ShopAccountSessionResponse google(String domain, ShopGoogleLoginRequest request) {
        Storefront storefront = support.storefront(domain);
        String clientId = requireEnabled().getGoogleClientId();
        if (clientId == null) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.ACCOUNT_DISABLED, "Il negozio non ha attivato l'accesso con Google");
        }
        GoogleIdentityServiceImpl.GoogleIdentity person = google.verify(request.credential(), clientId);
        ShopAccount account = accounts.findByGoogleSubject(person.subject())
                .or(() -> accounts.findByEmail(person.email()))
                .orElseGet(() -> accounts.save(new ShopAccount(
                        person.email(),
                        person.firstName() == null ? person.email() : person.firstName(),
                        person.lastName() == null ? "-" : person.lastName(),
                        null)));
        if (!person.subject().equals(account.getGoogleSubject())) {
            if (!account.isEmailVerified()) {
                // Chi si era registrato con questa email senza verificarla perde anche le sessioni aperte.
                tokens.closeAll(account);
            }
            account.linkGoogle(person.subject());
        }
        return open(account, storefront, request.cartToken());
    }

    @Override
    @Transactional
    public void logout(@Nullable String session) {
        tokens.close(session);
    }

    @Override
    public ShopAccountResponse me(@Nullable String session) {
        return toResponse(require(session));
    }

    @Override
    @Transactional
    public ShopAccountResponse update(@Nullable String session, ShopAccountUpdateRequest request) {
        ShopAccount account = require(session);
        account.updateProfile(request.firstName(), request.lastName(), Strings.trimToNull(request.phone()));
        return toResponse(account);
    }

    @Override
    public List<AccountOrderResponse> orders(@Nullable String session) {
        ShopAccount account = require(session);
        String email = account.isEmailVerified() ? account.getEmail() : null;
        return orders.ofAccount(account.getId(), email, Limit.of(MAX_ORDERS)).stream()
                .map(order -> new AccountOrderResponse(
                        order.getNumber(),
                        order.getToken(),
                        order.getStatus(),
                        views.customerStatusName(order),
                        order.getPlacedAt(),
                        order.getTotal(),
                        order.getCurrency(),
                        order.getLines().stream()
                                .mapToInt(OrderLine::getQuantity)
                                .sum()))
                .toList();
    }

    @Override
    @Transactional
    public void sendVerification(String domain, @Nullable String session) {
        ShopAccount account = require(session);
        String key = "verify:" + account.getId();
        limit(key, limits.maxFailuresPerEmail());
        attempts.record(key);
        if (!account.isEmailVerified()) {
            sendVerification(account, support.storefront(domain));
        }
    }

    @Override
    @Transactional
    public void verifyEmail(String token) {
        tokens.consume(token, AccountTokenPurpose.VERIFY_EMAIL)
                .orElseThrow(ShopAccountServiceImpl::expiredLink)
                .verifyEmail();
    }

    @Override
    @Transactional
    public void requestPasswordReset(String domain, String email, String clientIp) {
        Storefront storefront = support.storefront(domain);
        requireEnabled();
        String normalized = normalize(email);
        String emailKey = "reset:" + TenantContext.require() + ":" + normalized;
        String ipKey = "reset-ip:" + clientIp;
        limit(emailKey, limits.maxFailuresPerEmail());
        limit(ipKey, limits.maxFailuresPerIp());
        attempts.record(emailKey);
        attempts.record(ipKey);
        accounts.findByEmail(normalized).ifPresent(account -> {
            String secret =
                    tokens.issue(account, AccountTokenPurpose.RESET_PASSWORD).secret();
            messages.account(account, storefront, "account.reset", "/account/reset?token=" + secret);
        });
    }

    @Override
    @Transactional
    public void resetPassword(ShopPasswordChangeRequest request) {
        ShopAccount account = tokens.consume(request.token(), AccountTokenPurpose.RESET_PASSWORD)
                .orElseThrow(ShopAccountServiceImpl::expiredLink);
        account.changePassword(passwords.encode(request.password()));
        // Il link e' arrivato a quell'email: e' anche una verifica.
        account.verifyEmail();
        tokens.closeAll(account);
        attempts.clear("login:" + TenantContext.require() + ":" + account.getEmail());
    }

    @Override
    @Transactional
    public long deleteExpired() {
        return tokens.deleteExpired();
    }

    // --- supporto ------------------------------------------------------------------------------

    private ShopAccountSessionResponse open(ShopAccount account, Storefront storefront, @Nullable String cartToken) {
        ShopAccountTokenServiceImpl.Issued session = tokens.issue(account, AccountTokenPurpose.SESSION);
        return new ShopAccountSessionResponse(
                session.secret(),
                session.expiresAt(),
                toResponse(account),
                carts.joinAccount(storefront, cartToken, account.getId()));
    }

    private void sendVerification(ShopAccount account, Storefront storefront) {
        String secret = tokens.issue(account, AccountTokenPurpose.VERIFY_EMAIL).secret();
        messages.account(account, storefront, "account.verify", "/account/verify?token=" + secret);
    }

    private ShopAccount require(@Nullable String session) {
        return tokens.account(session)
                .orElseThrow(() -> new OrbitaException(EcommerceErrorCode.ACCOUNT_REQUIRED, "Accedi per continuare"));
    }

    private ShopSettings requireEnabled() {
        ShopSettings current = settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
        if (!current.isAccountsEnabled()) {
            throw new BusinessRuleException(EcommerceErrorCode.ACCOUNT_DISABLED, "Il negozio non usa gli account");
        }
        return current;
    }

    private void limit(String key, int max) {
        Duration wait = attempts.waitFor(key, max);
        if (!wait.isZero()) {
            throw new OrbitaException(
                    EcommerceErrorCode.ACCOUNT_TOO_MANY_ATTEMPTS,
                    "Troppi tentativi: riprova tra " + AttemptLimiter.describe(wait));
        }
    }

    private static OrbitaException expiredLink() {
        return new OrbitaException(EcommerceErrorCode.ACCOUNT_LINK_EXPIRED, "Il link non e' valido o e' scaduto");
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static ShopAccountResponse toResponse(ShopAccount account) {
        return new ShopAccountResponse(
                account.getEmail(),
                account.getFirstName(),
                account.getLastName(),
                account.getPhone(),
                account.isEmailVerified(),
                account.getPasswordHash() != null);
    }
}
