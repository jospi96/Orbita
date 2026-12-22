package it.orbita.marketing.service.impl;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.marketing.dao.MarketingContactRepository;
import it.orbita.marketing.entity.MarketingContact;
import it.orbita.marketing.model.ContactSource;
import it.orbita.marketing.model.NewsletterStatus;
import it.orbita.shared.util.Strings;

/** Trova o crea i contatti e manda le conferme: serve al negozio, al gestionale e ai promemoria. */
@Service
class ContactRegistryServiceImpl {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final MarketingContactRepository contacts;
    private final MarketingMailServiceImpl mails;
    private final Clock clock;

    ContactRegistryServiceImpl(MarketingContactRepository contacts, MarketingMailServiceImpl mails, Clock clock) {
        this.contacts = contacts;
        this.mails = mails;
        this.clock = clock;
    }

    MarketingContact findOrCreate(UUID storefrontId, String email, String language, ContactSource source) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return contacts.findByStorefrontIdAndEmail(storefrontId, normalized)
                .orElseGet(() ->
                        contacts.save(new MarketingContact(storefrontId, normalized, language, randomToken(), source)));
    }

    /** Chi e' gia' iscritto non riceve niente; gli altri il link di conferma. */
    MarketingContact requestSubscription(
            UUID storefrontId, String email, @Nullable String firstName, String language, ContactSource source) {
        MarketingContact contact = findOrCreate(storefrontId, email, language, source);
        if (contact.getNewsletter() != NewsletterStatus.SUBSCRIBED) {
            contact.request(Strings.trimToNull(firstName), language, source, clock.instant());
            mails.confirmation(contact);
        }
        return contact;
    }

    private static String randomToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
