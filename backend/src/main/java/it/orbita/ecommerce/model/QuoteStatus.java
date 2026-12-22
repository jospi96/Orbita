package it.orbita.ecommerce.model;

/** Stato di un preventivo. "Scaduto" non e' uno stato: dipende dalla data di validita'. */
public enum QuoteStatus {
    /** In preparazione, o modificato e non ancora rimandato: il cliente non lo vede. */
    DRAFT,
    SENT,
    ACCEPTED,
    ORDERED,
    CANCELLED
}
