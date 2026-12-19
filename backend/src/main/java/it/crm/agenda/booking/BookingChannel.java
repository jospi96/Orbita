package it.crm.agenda.booking;

public enum BookingChannel {
    WEB,
    TELEGRAM,
    WHATSAPP,
    STAFF;

    public boolean isOnline() {
        return this != STAFF;
    }
}
