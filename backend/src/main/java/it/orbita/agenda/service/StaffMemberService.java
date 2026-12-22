package it.orbita.agenda.service;

import java.util.UUID;

import it.orbita.agenda.dto.CreateStaffMemberRequest;
import it.orbita.agenda.dto.OperatorResponse;
import it.orbita.agenda.dto.StaffProfileRequest;
import it.orbita.identity.dto.MemberResponse;

/** Lo staff visto dalla gestione utenti: ogni operatore e' un utente dell'azienda. */
public interface StaffMemberService {

    /** Crea l'utente e il suo operatore: se una delle due parti non va bene non resta nulla. */
    MemberResponse create(CreateStaffMemberRequest request);

    /** Mette in agenda un utente che c'e' gia', o ne cambia i dati da operatore. */
    OperatorResponse save(UUID userId, StaffProfileRequest request);

    /** Toglie l'utente dall'agenda; rifiutato se ha ancora appuntamenti futuri. */
    void remove(UUID userId);

    /**
     * L'utente non fa piu' parte dell'azienda: esce dall'agenda. Con appuntamenti futuri ci resta, per
     * poterli spostare, ma i clienti non possono piu' prenotarlo.
     */
    void onMemberRemoved(UUID userId);
}
