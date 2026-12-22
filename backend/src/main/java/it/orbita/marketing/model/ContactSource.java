package it.orbita.marketing.model;

/** Da dove arriva un contatto; con le date e' la prova del consenso. */
public enum ContactSource {
    FOOTER,
    CHECKOUT,
    /** Aggiunto dall'azienda: anche lui deve confermare dal link. */
    MANUAL,
    CART
}
