package it.orbita.product.model;

/**
 * Dove si vende il prodotto: in bozza non si vende; "in vendita localmente" vale solo per la cassa
 * e il negozio fisico; "pubblicato" compare anche nella vetrina online.
 */
public enum ProductStatus {
    DRAFT,
    LOCAL,
    PUBLISHED
}
