package it.orbita.agenda.service;

import java.util.UUID;

import it.orbita.agenda.entity.BookingRules;

/** Regole di prenotazione in vigore per una sede. Uso interno al modulo Agenda. */
public interface BookingRulesService {

    /** Regole della sede, altrimenti del tenant, altrimenti i valori predefiniti della piattaforma. */
    BookingRules forLocation(UUID locationId);
}
