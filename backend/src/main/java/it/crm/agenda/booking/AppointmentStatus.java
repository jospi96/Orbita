package it.crm.agenda.booking;

/**
 * Stati dell'appuntamento. "Confermato ma rifiutabile" e' CONFIRMED con
 * {@code rejectableUntil} nel futuro.
 */
public enum AppointmentStatus {
    CONFIRMED,
    RECONFIRMED,
    REJECTED,
    CANCELLED,
    COMPLETED,
    NO_SHOW;

    public boolean occupiesSlot() {
        return this == CONFIRMED || this == RECONFIRMED || this == COMPLETED || this == NO_SHOW;
    }
}
