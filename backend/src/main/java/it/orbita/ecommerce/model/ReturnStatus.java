package it.orbita.ecommerce.model;

/** Percorso di un reso: lo chiede il cliente, lo decide l'azienda, si rimborsa quando la merce e' rientrata. */
public enum ReturnStatus {
    REQUESTED,
    APPROVED,
    REJECTED,
    /** La merce e' tornata in azienda: si puo' rimborsare. */
    RECEIVED,
    REFUNDED
}
