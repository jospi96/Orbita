package it.orbita.marketplace.model;

/** Stato di un articolo su un canale. */
public enum ListingStatus {
    /** Da pubblicare: aspetta il prossimo giro o che torni disponibile. */
    PENDING,
    PUBLISHED,
    /** Rifiutato dal canale; si riprova quando cambia la scheda o dopo qualche ora. */
    ERROR
}
