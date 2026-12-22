package it.orbita.helpdesk.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.dto.SupportPageResponse;
import it.orbita.helpdesk.dto.SupportRequestResponse;
import it.orbita.helpdesk.model.SupportStatus;

/** Richieste di assistenza gestite dallo staff. */
public interface SupportService {

    SupportPageResponse search(@Nullable SupportStatus status, int page, int size);

    SupportRequestResponse get(UUID id);

    /** Risponde al cliente e gli manda la risposta via email. */
    SupportRequestResponse answer(UUID id, String author, String message);

    SupportRequestResponse close(UUID id);

    SupportRequestResponse reopen(UUID id);
}
