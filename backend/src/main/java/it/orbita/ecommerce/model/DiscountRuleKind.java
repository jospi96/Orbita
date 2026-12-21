package it.orbita.ecommerce.model;

/** Tipo di regola automatica. */
public enum DiscountRuleKind {
    /** Sconto quando i prodotti interessati superano una spesa minima. */
    SPEND_THRESHOLD,
    /** Compri N paghi M: ogni N pezzi interessati, i N-M meno cari sono gratis. */
    BUY_X_PAY_Y
}
