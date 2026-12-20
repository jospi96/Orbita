package it.orbita.ecommerce.model;

/** Su cosa si basa una tariffa di spedizione. */
public enum ShippingRateBasis {
    /** Prezzo fisso, sempre valido nella zona. */
    FLAT,
    /** Valida se il peso dell'ordine (in grammi) e' nell'intervallo. */
    WEIGHT,
    /** Valida se il totale dei prodotti (in euro) e' nell'intervallo. */
    AMOUNT
}
