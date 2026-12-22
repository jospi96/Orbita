package it.orbita.ecommerce.model;

/** Come il cliente compra dal link di un preventivo. */
public enum QuotePaymentMode {
    /** Paga subito dal link. */
    PAY_NOW,
    /** Prima accetta il preventivo, che cosi' non scade piu', e paga in un secondo momento dallo stesso link. */
    ACCEPT_FIRST
}
