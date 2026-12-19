package it.orbita.identity.model;

/** Permessi granulari. I ruoli sono insiemi di permessi (vedi analisi funzionale, sezione Ruoli). */
public enum Permission {
    LOCATIONS_CONFIGURE,
    CATALOG_CONFIGURE,
    STAFF_MANAGE,
    USERS_MANAGE,
    BOOKING_RULES_CONFIGURE,
    AGENDA_VIEW_ALL,
    AGENDA_EDIT_ALL,
    AGENDA_EDIT_OWN,
    BOOKING_REJECT,
    BOOKING_FORCE,
    ABSENCES_MANAGE,
    ABSENCES_REQUEST,
    CUSTOMERS_MANAGE,
    CUSTOMERS_READ
}
