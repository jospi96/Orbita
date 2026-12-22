package it.orbita.ecommerce.model;

/** Cosa manca a un ordine arrivato da un marketplace: lo completa l'operatore. */
public enum OrderGap {
    /** Nome del cliente. */
    CUSTOMER,
    /** Indirizzo di consegna, tutto o in parte. */
    ADDRESS,
    /** Il marketplace non ha comunicato i prezzi. */
    PRICES,
    /** Un articolo venduto non corrisponde a nessun prodotto: non si conosce la sua aliquota IVA. */
    PRODUCT,
    /** In magazzino non c'era abbastanza merce: lo scarico va rifatto. */
    STOCK
}
