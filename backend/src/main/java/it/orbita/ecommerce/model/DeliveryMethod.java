package it.orbita.ecommerce.model;

/** Come arriva la merce al cliente. */
public enum DeliveryMethod {
    /** Spedizione all'indirizzo del cliente con una tariffa del negozio. */
    SHIPPING,
    /** Ritiro in un punto di ritiro dell'azienda. */
    PICKUP,
    /** Nessuna consegna fisica: l'ordine contiene solo prodotti virtuali. */
    NONE
}
