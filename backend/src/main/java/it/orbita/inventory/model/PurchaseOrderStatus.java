package it.orbita.inventory.model;

/** Stato di un ordine al fornitore. */
public enum PurchaseOrderStatus {
    /** In preparazione, modificabile. */
    DRAFT,
    /** Inviato al fornitore, in attesa della merce. */
    SENT,
    /** Arrivata una parte della merce. */
    PARTIAL,
    /** Arrivata tutta la merce. */
    RECEIVED,
    CANCELLED
}
