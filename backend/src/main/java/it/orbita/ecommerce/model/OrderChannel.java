package it.orbita.ecommerce.model;

/** Da dove arriva una vendita. */
public enum OrderChannel {
    SHOP,
    QUOTE,
    /** Venduto su un marketplace: quale, lo dice l'ordine. */
    MARKETPLACE
}
