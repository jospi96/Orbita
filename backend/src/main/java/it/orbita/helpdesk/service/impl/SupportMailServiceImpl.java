package it.orbita.helpdesk.service.impl;

import java.util.Locale;
import java.util.ResourceBundle;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import it.orbita.customer.event.CustomerMessageRequested;
import it.orbita.helpdesk.entity.SupportRequest;
import it.orbita.helpdesk.service.SupportSettingsService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.service.TenantService;

/** Email dell'assistenza: al cliente nella lingua della richiesta, allo staff in italiano. */
@Service
class SupportMailServiceImpl {

    private static final String BUNDLE = "support-messages";
    private static final int MAX_EXCERPT = 2000;

    private final TenantService tenants;
    private final SupportSettingsService settings;
    private final ApplicationEventPublisher events;
    private final String baseUrl;

    SupportMailServiceImpl(
            TenantService tenants,
            SupportSettingsService settings,
            ApplicationEventPublisher events,
            @Value("${orbita.shop.base-url:}") String baseUrl) {
        this.tenants = tenants;
        this.settings = settings;
        this.events = events;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    /**
     * Conferma con il link per seguire la domanda. Non riporta il messaggio: l'email non e' verificata e
     * chi scrive potrebbe usarci per mandare testi suoi a un altro.
     */
    void questionReceived(SupportRequest request) {
        ResourceBundle texts = texts(request);
        toCustomer(
                request,
                texts.getString("question.subject").formatted(request.getNumber()),
                texts.getString("question.body")
                        .formatted(request.getNumber(), howToReply(request, texts), companyName()));
    }

    /** L'email riporta l'inizio della risposta: la conversazione intera sta nell'area cliente o nel link. */
    void staffAnswered(SupportRequest request, String message) {
        ResourceBundle texts = texts(request);
        toCustomer(
                request,
                texts.getString("answer.subject").formatted(request.getNumber(), request.getSubject()),
                texts.getString("answer.body")
                        .formatted(
                                request.getCustomerName(),
                                request.getNumber(),
                                excerpt(message),
                                howToReply(request, texts),
                                companyName()));
    }

    /** Il cliente ha scritto: lo sa subito chi deve rispondere. */
    void customerWrote(SupportRequest request, String message) {
        String page = baseUrl.isBlank() ? "dalla pagina Assistenza di Orbita" : "da qui:\n" + baseUrl + "/assistenza";
        String body = """
                %s (%s) ha scritto a %s:

                %s

                Rispondi %s
                La risposta arriva al cliente per email.""".formatted(
                        request.getCustomerName(), request.getCustomerEmail(), companyName(), excerpt(message), page);
        settings.get()
                .recipients()
                .forEach(email -> send(
                        request,
                        "Assistenza",
                        email,
                        "Domanda di un cliente %s: %s".formatted(request.getNumber(), request.getSubject()),
                        body));
    }

    /** Chi ha il link risponde da li', gli altri dal loro account. La pagina del salone vale per ogni azienda. */
    private String howToReply(SupportRequest request, ResourceBundle texts) {
        if (request.getLinkToken() == null) {
            return texts.getString("reply.account");
        }
        return baseUrl.isBlank()
                ? texts.getString("reply.page")
                : texts.getString("reply.link")
                        .formatted(baseUrl + "/prenota/domande/" + request.getLinkToken() + "?salone="
                                + TenantContext.require());
    }

    private void toCustomer(SupportRequest request, String subject, String body) {
        send(request, request.getCustomerName(), request.getCustomerEmail(), subject, body);
    }

    private void send(SupportRequest request, String name, String email, String subject, String body) {
        events.publishEvent(
                new CustomerMessageRequested(TenantContext.require(), request.getId(), name, email, subject, body));
    }

    private String companyName() {
        UUID tenant = TenantContext.require();
        return tenants.get(tenant).name();
    }

    private static String excerpt(String message) {
        String text = message.strip();
        return text.length() > MAX_EXCERPT ? text.substring(0, MAX_EXCERPT) + "…" : text;
    }

    private static ResourceBundle texts(SupportRequest request) {
        return ResourceBundle.getBundle(
                BUNDLE,
                Locale.of(request.getLanguage()),
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }
}
