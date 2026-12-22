package it.orbita.notification.model;

/** Modello di messaggio da inviare. */
public enum NotificationTemplate {
    BOOKING_CONFIRMED,
    BOOKING_REJECTED,
    RECONFIRMATION_REQUEST,
    DAY_REMINDER,
    APPOINTMENT_CANCELLED,
    APPOINTMENT_RESCHEDULED,
    WAITING_LIST_SLOT_FREED,
    /** Messaggio gia' scritto da un altro modulo (es. avvisi degli ordini del negozio). */
    DIRECT_MESSAGE
}
