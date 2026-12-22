package it.orbita.consulting.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dto.OfferFile;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.Offer;
import it.orbita.consulting.model.OfferStatus;
import it.orbita.consulting.util.OfferPdf;
import it.orbita.identity.service.UserService;
import it.orbita.notification.dto.FileMail;
import it.orbita.notification.service.FileMailService;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.service.TenantService;

/** PDF, link ed email delle offerte. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class OfferMailServiceImpl {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String PDF = "application/pdf";

    private final ConsultingSettingsServiceImpl settings;
    private final ClientCompanyServiceImpl clients;
    private final TenantService tenants;
    private final UserService users;
    private final FileMailService mails;
    private final Clock clock;
    private final String baseUrl;

    OfferMailServiceImpl(
            ConsultingSettingsServiceImpl settings,
            ClientCompanyServiceImpl clients,
            TenantService tenants,
            UserService users,
            FileMailService mails,
            Clock clock,
            @Value("${orbita.shop.base-url:}") String baseUrl) {
        this.settings = settings;
        this.clients = clients;
        this.tenants = tenants;
        this.users = users;
        this.mails = mails;
        this.clock = clock;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneId.of("Europe/Rome"));
    }

    /** Link del cliente; nullo se l'indirizzo dell'app non e' configurato. */
    @Nullable
    String link(Offer offer) {
        return baseUrl.isBlank() ? null : baseUrl + "/offerta/" + offer.getToken();
    }

    String companyName() {
        return tenants.get(TenantContext.require()).name();
    }

    OfferFile pdf(Offer offer) {
        ClientCompany client = clients.require(offer.getClientId());
        OfferPdf.Header header = new OfferPdf.Header(
                companyName(), settings.current().getLetterhead(), client.getName(), client.getVatId());
        LocalDate day =
                offer.getSentAt() == null ? today() : LocalDate.ofInstant(offer.getSentAt(), ZoneId.of("Europe/Rome"));
        return new OfferFile("offerta-" + offer.getNumber() + ".pdf", OfferPdf.write(offer, header, day));
    }

    void toClient(Offer offer) {
        String company = companyName();
        StringBuilder body = new StringBuilder("Buongiorno ")
                .append(offer.getContactName())
                .append(",\n\nin allegato trova l'offerta ")
                .append(offer.getNumber())
                .append(" di ")
                .append(company)
                .append(": ")
                .append(offer.getTitle())
                .append(".\n");
        if (offer.getMessage() != null) {
            body.append('\n').append(offer.getMessage()).append('\n');
        }
        String link = link(offer);
        if (link != null) {
            body.append("\nPer leggerla e rispondere:\n").append(link).append('\n');
        }
        body.append("\nL'offerta e' valida fino al ")
                .append(DATE.format(offer.getValidUntil()))
                .append(".\n\n")
                .append(company);
        queue(
                offer,
                List.of(offer.getContactEmail()),
                "Offerta " + offer.getNumber() + " - " + company,
                body.toString());
    }

    /** Avvisa l'azienda che il cliente ha risposto. */
    void answered(Offer offer) {
        String email = settings.current().getNotificationEmail();
        List<String> recipients = email == null ? users.adminEmails() : List.of(email);
        boolean accepted = offer.getStatus() == OfferStatus.ACCEPTED;
        String client = clients.require(offer.getClientId()).getName();
        String subject = "Offerta " + offer.getNumber() + (accepted ? " accettata" : " rifiutata") + " da " + client;
        String body = subject + ".\nHa risposto: " + offer.getAnsweredBy() + ".\n"
                + (offer.getDeclineReason() == null ? "" : "Motivo: " + offer.getDeclineReason() + "\n")
                + (accepted ? "\nLa commessa e' gia' in Orbita, nella sezione Consulenza.\n" : "");
        queue(offer, recipients, subject, body);
    }

    private void queue(Offer offer, List<String> recipients, String subject, String body) {
        OfferFile file = pdf(offer);
        mails.queue(new FileMail(
                TenantContext.require(), offer.getId(), recipients, subject, body, file.name(), PDF, file.content()));
    }
}
