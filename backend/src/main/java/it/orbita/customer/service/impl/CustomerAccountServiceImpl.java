package it.orbita.customer.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dao.CustomerAccountRepository;
import it.orbita.customer.dto.CustomerAccountLink;
import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.dto.CustomerProfileRequest;
import it.orbita.customer.dto.CustomerRegisterRequest;
import it.orbita.customer.dto.CustomerSession;
import it.orbita.customer.entity.CustomerAccount;
import it.orbita.customer.exception.CustomerErrorCode;
import it.orbita.customer.model.AccountTokenPurpose;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.AttemptLimiter;
import it.orbita.shared.security.SecurityProperties;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.Strings;

/** Account dei clienti: registrazione, accesso con password o Google e recupero della password. */
@Service
@Transactional(readOnly = true)
class CustomerAccountServiceImpl implements CustomerAccountService {

    private final CustomerAccountRepository accounts;
    private final CustomerAccountTokenServiceImpl tokens;
    private final PasswordEncoder passwords;
    private final AttemptLimiter attempts;
    private final SecurityProperties.Login limits;

    /** Hash di una password qualsiasi: il login costa uguale anche se l'email non esiste. */
    private final String dummyHash;

    CustomerAccountServiceImpl(
            CustomerAccountRepository accounts,
            CustomerAccountTokenServiceImpl tokens,
            PasswordEncoder passwords,
            SecurityProperties security,
            Clock clock) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.passwords = passwords;
        this.limits = security.login();
        this.attempts = new AttemptLimiter(limits.window(), clock);
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Override
    @Transactional
    public CustomerSession register(CustomerRegisterRequest request, String clientIp) {
        limit("signup-ip:" + clientIp, limits.maxFailuresPerIp());
        attempts.record("signup-ip:" + clientIp);
        String email = normalize(request.email());
        if (accounts.findByEmail(email).isPresent()) {
            throw new BusinessRuleException(
                    CustomerErrorCode.ACCOUNT_EXISTS, "C'e' gia' un account con questa email: accedi");
        }
        CustomerAccount account = new CustomerAccount(
                email, request.firstName(), request.lastName(), Strings.trimToNull(request.phone()));
        account.changePassword(passwords.encode(request.password()));
        return open(accounts.save(account));
    }

    @Override
    @Transactional
    public CustomerSession login(String email, String password, String clientIp) {
        String normalized = normalize(email);
        String emailKey = "login:" + TenantContext.require() + ":" + normalized;
        String ipKey = "login-ip:" + clientIp;
        limit(emailKey, limits.maxFailuresPerEmail());
        limit(ipKey, limits.maxFailuresPerIp());
        CustomerAccount account = accounts.findByEmail(normalized).orElse(null);
        String hash = account == null || account.getPasswordHash() == null ? dummyHash : account.getPasswordHash();
        boolean matches = passwords.matches(password, hash);
        if (account == null || account.getPasswordHash() == null || !matches) {
            attempts.record(emailKey);
            attempts.record(ipKey);
            throw new OrbitaException(CustomerErrorCode.ACCOUNT_LOGIN_FAILED, "Email o password non corretti");
        }
        attempts.clear(emailKey);
        return open(account);
    }

    @Override
    @Transactional
    public CustomerSession enterWithGoogle(
            String subject, String email, @Nullable String firstName, @Nullable String lastName) {
        CustomerAccount account = accounts.findByGoogleSubject(subject)
                .or(() -> accounts.findByEmail(email))
                .orElseGet(() -> accounts.save(new CustomerAccount(
                        email, firstName == null ? email : firstName, lastName == null ? "-" : lastName, null)));
        if (!subject.equals(account.getGoogleSubject())) {
            if (!account.isEmailVerified()) {
                // Chi si era registrato con questa email senza verificarla perde anche le sessioni aperte.
                tokens.closeAll(account);
            }
            account.linkGoogle(subject);
        }
        return open(account);
    }

    @Override
    @Transactional
    public void logout(@Nullable String session) {
        tokens.close(session);
    }

    @Override
    public Optional<CustomerIdentity> find(@Nullable String session) {
        return tokens.account(session).map(CustomerAccountServiceImpl::identity);
    }

    @Override
    public CustomerIdentity require(@Nullable String session) {
        return identity(entered(session));
    }

    @Override
    public Optional<CustomerIdentity> findById(UUID accountId) {
        return accounts.findById(accountId).map(CustomerAccountServiceImpl::identity);
    }

    @Override
    @Transactional
    public CustomerIdentity update(@Nullable String session, CustomerProfileRequest request) {
        CustomerAccount account = entered(session);
        account.updateProfile(request.firstName(), request.lastName(), Strings.trimToNull(request.phone()));
        return identity(account);
    }

    @Override
    @Transactional
    public CustomerAccountLink verificationLink(UUID accountId) {
        CustomerAccount account =
                accounts.findById(accountId).orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
        return link(account, AccountTokenPurpose.VERIFY_EMAIL);
    }

    @Override
    @Transactional
    public Optional<CustomerAccountLink> newVerificationLink(@Nullable String session) {
        CustomerAccount account = entered(session);
        String key = "verify:" + account.getId();
        limit(key, limits.maxFailuresPerEmail());
        attempts.record(key);
        return account.isEmailVerified()
                ? Optional.empty()
                : Optional.of(link(account, AccountTokenPurpose.VERIFY_EMAIL));
    }

    @Override
    @Transactional
    public void verifyEmail(String token) {
        tokens.consume(token, AccountTokenPurpose.VERIFY_EMAIL)
                .orElseThrow(CustomerAccountServiceImpl::expiredLink)
                .verifyEmail();
    }

    @Override
    @Transactional
    public Optional<CustomerAccountLink> passwordResetLink(String email, String clientIp) {
        String normalized = normalize(email);
        String emailKey = "reset:" + TenantContext.require() + ":" + normalized;
        String ipKey = "reset-ip:" + clientIp;
        limit(emailKey, limits.maxFailuresPerEmail());
        limit(ipKey, limits.maxFailuresPerIp());
        attempts.record(emailKey);
        attempts.record(ipKey);
        return accounts.findByEmail(normalized).map(account -> link(account, AccountTokenPurpose.RESET_PASSWORD));
    }

    @Override
    @Transactional
    public void resetPassword(String token, String password) {
        CustomerAccount account = tokens.consume(token, AccountTokenPurpose.RESET_PASSWORD)
                .orElseThrow(CustomerAccountServiceImpl::expiredLink);
        account.changePassword(passwords.encode(password));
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

    private CustomerSession open(CustomerAccount account) {
        CustomerAccountTokenServiceImpl.Issued session = tokens.issue(account, AccountTokenPurpose.SESSION);
        return new CustomerSession(session.secret(), session.expiresAt(), identity(account));
    }

    private CustomerAccountLink link(CustomerAccount account, AccountTokenPurpose purpose) {
        return new CustomerAccountLink(
                identity(account), tokens.issue(account, purpose).secret());
    }

    private CustomerAccount entered(@Nullable String session) {
        return tokens.account(session)
                .orElseThrow(() -> new OrbitaException(CustomerErrorCode.ACCOUNT_REQUIRED, "Accedi per continuare"));
    }

    private void limit(String key, int max) {
        Duration wait = attempts.waitFor(key, max);
        if (!wait.isZero()) {
            throw new OrbitaException(
                    CustomerErrorCode.ACCOUNT_TOO_MANY_ATTEMPTS,
                    "Troppi tentativi: riprova tra " + AttemptLimiter.describe(wait));
        }
    }

    private static OrbitaException expiredLink() {
        return new OrbitaException(CustomerErrorCode.ACCOUNT_LINK_EXPIRED, "Il link non e' valido o e' scaduto");
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static CustomerIdentity identity(CustomerAccount account) {
        return new CustomerIdentity(
                account.getId(),
                account.getEmail(),
                account.getFirstName(),
                account.getLastName(),
                account.getPhone(),
                account.isEmailVerified(),
                account.getPasswordHash() != null);
    }
}
