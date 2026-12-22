package it.orbita.marketplace.model;

/** Effetto sul magazzino di una vendita fatta su un marketplace. */
public enum SaleStatus {
    /** Merce scaricata. */
    APPLIED,
    /** Merce non scaricata: va controllata a mano. */
    PROBLEM,
    /** Annullata sul marketplace; se era scaricata, la merce e' rientrata. */
    CANCELLED
}
