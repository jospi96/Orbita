package it.orbita.inventory.model;

/** Stato di una prenotazione. Una prenotazione attiva oltre la scadenza non blocca piu' la merce. */
public enum ReservationStatus {
    ACTIVE,
    CONFIRMED,
    RELEASED
}
