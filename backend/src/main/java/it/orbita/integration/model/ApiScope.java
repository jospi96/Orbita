package it.orbita.integration.model;

/** Cosa puo' fare una chiave dell'API pubblica. */
public enum ApiScope {
    PRODUCTS_READ,
    PRODUCTS_WRITE,
    STOCK_READ,
    STOCK_WRITE,
    ORDERS_READ,
    ORDERS_WRITE;

    /** Nome del permesso nella catena di sicurezza: non si confonde con quelli dello staff. */
    public String authority() {
        return "SCOPE_" + name();
    }
}
