package it.orbita.agenda.model;

/**
 * Stati dell'appuntamento. "Confermato ma rifiutabile" e' {@link #CONFIRMED} con
 * {@code rejectableUntil} nel futuro.
 */
public enum AppointmentStatus {
    CONFIRMED,
    RECONFIRMED,
    REJECTED,
    CANCELLED,
    COMPLETED,
    NO_SHOW;

    /** True se l'appuntamento tiene occupato l'operatore nel suo intervallo. */
    public boolean occupiesSlot() {
        return this == CONFIRMED || this == RECONFIRMED || this == COMPLETED || this == NO_SHOW;
    }

    /** True se l'appuntamento puo' ancora essere modificato (disdetto, riconfermato, ...). */
    public boolean isActive() {
        return this == CONFIRMED || this == RECONFIRMED;
    }
}
