package it.orbita.customer.service.impl;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerAccountLink;
import it.orbita.customer.dto.CustomerRegisterRequest;
import it.orbita.customer.dto.CustomerSession;
import it.orbita.customer.event.CustomerMessageRequested;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.customer.service.CustomerAreaService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.service.TenantService;

@Service
@Transactional
class CustomerAreaServiceImpl implements CustomerAreaService {

    private static final Logger LOG = LoggerFactory.getLogger(CustomerAreaServiceImpl.class);

    private final CustomerAccountService accounts;
    private final TenantService tenants;
    private final ApplicationEventPublisher events;
    private final String baseUrl;

    CustomerAreaServiceImpl(
            CustomerAccountService accounts,
            TenantService tenants,
            ApplicationEventPublisher events,
            @Value("${orbita.shop.base-url:}") String baseUrl) {
        this.accounts = accounts;
        this.tenants = tenants;
        this.events = events;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    @Override
    public CustomerSession register(CustomerRegisterRequest request, String clientIp) {
        CustomerSession session = accounts.register(request, clientIp);
        verification(accounts.verificationLink(session.account().id()));
        return session;
    }

    @Override
    public void sendVerification(@Nullable String session) {
        accounts.newVerificationLink(session).ifPresent(this::verification);
    }

    @Override
    public void requestPasswordReset(String email, String clientIp) {
        accounts.passwordResetLink(email, clientIp)
                .ifPresent(link -> send(link, "reset", "Nuova password per %s", """
                                Scegli una nuova password per il tuo account su %s:
                                %s

                                Il link vale un'ora. Se non l'hai chiesto tu, ignora questo messaggio."""));
    }

    private void verification(CustomerAccountLink link) {
        send(link, "verify", "Conferma la tua email per %s", """
                Conferma il tuo indirizzo email per completare l'account su %s:
                %s

                Il link vale 3 giorni. Se non hai creato tu l'account, ignora questo messaggio.""");
    }

    private void send(CustomerAccountLink link, String page, String subject, String text) {
        if (baseUrl.isBlank()) {
            // L'indirizzo non si prende dalla richiesta: chi la scrive potrebbe farsi mandare il segreto.
            LOG.warn("Manca l'indirizzo dell'app (ORBITA_SHOP_BASE_URL): email all'account non mandata");
            return;
        }
        UUID tenant = TenantContext.require();
        String company = tenants.get(tenant).name();
        String url = baseUrl + "/prenota/account/" + page + "?salone=" + tenant + "&token=" + link.secret();
        events.publishEvent(new CustomerMessageRequested(
                tenant,
                link.account().id(),
                link.account().firstName(),
                link.account().email(),
                subject.formatted(company),
                "Ciao " + link.account().firstName() + ",\n\n" + text.formatted(company, url) + "\n\n" + company));
    }
}
