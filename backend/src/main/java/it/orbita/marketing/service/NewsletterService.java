package it.orbita.marketing.service;

import it.orbita.marketing.dto.ContactPreferences;
import it.orbita.marketing.dto.ContactPreferencesRequest;
import it.orbita.marketing.dto.NewsletterInfo;
import it.orbita.marketing.dto.NewsletterSubscribeRequest;

/** Iscrizione alla newsletter dal negozio, con conferma via email, e preferenze di chi riceve le email. */
public interface NewsletterService {

    NewsletterInfo info(String domain);

    /** Manda il link di conferma; la risposta non dice se l'email era gia' iscritta. */
    void subscribe(String domain, NewsletterSubscribeRequest request, String clientIp);

    ContactPreferences confirm(String token);

    ContactPreferences preferences(String token);

    ContactPreferences updatePreferences(String token, ContactPreferencesRequest request);

    /** Disiscrizione in un clic dai programmi di posta: ferma newsletter e promemoria. */
    void unsubscribe(String token);
}
