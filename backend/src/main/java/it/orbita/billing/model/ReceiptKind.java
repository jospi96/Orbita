package it.orbita.billing.model;

/** Motivo di una riga del registro dei corrispettivi. */
public enum ReceiptKind {
    SALE,
    REFUND,
    /** Storno: per la vendita e' stata poi emessa una fattura. */
    INVOICED
}
