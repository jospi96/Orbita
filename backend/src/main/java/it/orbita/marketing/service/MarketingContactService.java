package it.orbita.marketing.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.marketing.dto.ContactPageResponse;
import it.orbita.marketing.dto.ContactRequest;
import it.orbita.marketing.dto.ContactResponse;
import it.orbita.marketing.model.NewsletterStatus;

/** Contatti del marketing nel gestionale. */
public interface MarketingContactService {

    ContactPageResponse search(@Nullable NewsletterStatus newsletter, @Nullable String q, int page, int size);

    ContactResponse add(ContactRequest request);

    ContactResponse unsubscribe(UUID id);

    /** Cancella il contatto e i suoi promemoria, es. se chiede di togliere i suoi dati. */
    void delete(UUID id);

    /** Iscritti confermati in CSV. */
    String export();
}
