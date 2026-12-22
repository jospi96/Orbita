package it.orbita.customer.model;

/** Canale preferito per promemoria e avvisi. Telegram e' gratuito; WhatsApp ha un costo per messaggio. */
public enum ContactChannel {
    EMAIL,
    TELEGRAM,
    WHATSAPP,
    /** Per ora usato solo dagli avvisi del negozio online. */
    SMS
}
