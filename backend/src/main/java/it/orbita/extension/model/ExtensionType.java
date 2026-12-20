package it.orbita.extension.model;

/** Punto del sistema in cui un'estensione si aggancia. */
public enum ExtensionType {
    /** Metodo di pagamento al checkout (carta, PayPal, bonifico, contrassegno...). */
    PAYMENT,
    /** Spedizione e corrieri. */
    SHIPPING,
    /** Consegna di un prodotto virtuale (file, licenza, gift card, accesso...). */
    VIRTUAL_DELIVERY,
    /** Invio delle fatture elettroniche allo SDI tramite un intermediario. */
    E_INVOICING,
    /** Pubblicazione del catalogo su marketplace e cataloghi esterni. */
    MARKETPLACE
}
