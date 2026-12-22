package it.orbita.ecommerce.service.impl;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.dto.CustomerProfileRequest;
import it.orbita.customer.dto.CustomerRegisterRequest;
import it.orbita.customer.dto.CustomerSession;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dto.AccountOrderResponse;
import it.orbita.ecommerce.dto.ShopAccountLoginRequest;
import it.orbita.ecommerce.dto.ShopAccountRegisterRequest;
import it.orbita.ecommerce.dto.ShopAccountResponse;
import it.orbita.ecommerce.dto.ShopAccountSessionResponse;
import it.orbita.ecommerce.dto.ShopAccountUpdateRequest;
import it.orbita.ecommerce.dto.ShopGoogleLoginRequest;
import it.orbita.ecommerce.dto.ShopPasswordChangeRequest;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.ShopAccountService;
import it.orbita.shared.exception.BusinessRuleException;

/** Account dei clienti visti dal negozio: carrello unito, ordini ed email con i link dell'insegna. */
@Service
@Transactional(readOnly = true)
class ShopAccountServiceImpl implements ShopAccountService {

    private final CustomerAccountService accounts;
    private final ShopSettingsRepository settings;
    private final ShopSupportServiceImpl support;
    private final ShopCartServiceImpl carts;
    private final CustomerOrderServiceImpl orders;
    private final GoogleIdentityServiceImpl google;
    private final ShopMessageServiceImpl messages;

    ShopAccountServiceImpl(
            CustomerAccountService accounts,
            ShopSettingsRepository settings,
            ShopSupportServiceImpl support,
            ShopCartServiceImpl carts,
            CustomerOrderServiceImpl orders,
            GoogleIdentityServiceImpl google,
            ShopMessageServiceImpl messages) {
        this.accounts = accounts;
        this.settings = settings;
        this.support = support;
        this.carts = carts;
        this.orders = orders;
        this.google = google;
        this.messages = messages;
    }

    @Override
    @Transactional
    public ShopAccountSessionResponse register(String domain, ShopAccountRegisterRequest request, String clientIp) {
        Storefront storefront = support.storefront(domain);
        requireEnabled();
        CustomerSession session = accounts.register(
                new CustomerRegisterRequest(
                        request.email(), request.firstName(), request.lastName(), request.phone(), request.password()),
                clientIp);
        messages.verifyAccount(accounts.verificationLink(session.account().id()), storefront);
        return open(session, storefront, request.cartToken());
    }

    @Override
    @Transactional
    public ShopAccountSessionResponse login(String domain, ShopAccountLoginRequest request, String clientIp) {
        Storefront storefront = support.storefront(domain);
        requireEnabled();
        return open(accounts.login(request.email(), request.password(), clientIp), storefront, request.cartToken());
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
        return open(
                accounts.enterWithGoogle(person.subject(), person.email(), person.firstName(), person.lastName()),
                storefront,
                request.cartToken());
    }

    @Override
    @Transactional
    public void logout(@Nullable String session) {
        accounts.logout(session);
    }

    @Override
    public ShopAccountResponse me(@Nullable String session) {
        return toResponse(accounts.require(session));
    }

    @Override
    @Transactional
    public ShopAccountResponse update(@Nullable String session, ShopAccountUpdateRequest request) {
        return toResponse(accounts.update(
                session, new CustomerProfileRequest(request.firstName(), request.lastName(), request.phone())));
    }

    @Override
    public List<AccountOrderResponse> orders(@Nullable String session) {
        return orders.ofAccount(session);
    }

    @Override
    @Transactional
    public void sendVerification(String domain, @Nullable String session) {
        Storefront storefront = support.storefront(domain);
        accounts.newVerificationLink(session).ifPresent(link -> messages.verifyAccount(link, storefront));
    }

    @Override
    @Transactional
    public void verifyEmail(String token) {
        accounts.verifyEmail(token);
    }

    @Override
    @Transactional
    public void requestPasswordReset(String domain, String email, String clientIp) {
        Storefront storefront = support.storefront(domain);
        requireEnabled();
        accounts.passwordResetLink(email, clientIp).ifPresent(link -> messages.resetPassword(link, storefront));
    }

    @Override
    @Transactional
    public void resetPassword(ShopPasswordChangeRequest request) {
        accounts.resetPassword(request.token(), request.password());
    }

    // --- supporto ------------------------------------------------------------------------------

    private ShopAccountSessionResponse open(
            CustomerSession session, Storefront storefront, @Nullable String cartToken) {
        return new ShopAccountSessionResponse(
                session.token(),
                session.expiresAt(),
                toResponse(session.account()),
                carts.joinAccount(storefront, cartToken, session.account().id()));
    }

    private ShopSettings requireEnabled() {
        ShopSettings current = settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
        if (!current.isAccountsEnabled()) {
            throw new BusinessRuleException(EcommerceErrorCode.ACCOUNT_DISABLED, "Il negozio non usa gli account");
        }
        return current;
    }

    private static ShopAccountResponse toResponse(CustomerIdentity account) {
        return new ShopAccountResponse(
                account.email(),
                account.firstName(),
                account.lastName(),
                account.phone(),
                account.emailVerified(),
                account.hasPassword());
    }
}
