package it.orbita.helpdesk.model;

public enum SupportStatus {
    /** Tocca allo staff: richiesta nuova o cliente che ha riscritto. */
    OPEN,
    /** Lo staff ha risposto: tocca al cliente. */
    ANSWERED,
    CLOSED
}
