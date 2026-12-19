package it.orbita.agenda.model;

/** Canale da cui arriva la prenotazione. */
public enum BookingChannel {
    WEB,
    TELEGRAM,
    WHATSAPP,
    STAFF;

    public boolean isOnline() {
        return this != STAFF;
    }
}
