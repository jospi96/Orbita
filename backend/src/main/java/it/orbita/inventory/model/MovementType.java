package it.orbita.inventory.model;

/** Tipi di movimento. Il segno della quantita' dice se la merce entra o esce. */
public enum MovementType {
    /** Carico di merce arrivata, con il costo d'acquisto facoltativo. */
    RECEIPT,
    /** Scarico per una vendita confermata. */
    SALE,
    /** Rientro della merce resa dal cliente. */
    RETURN,
    /** Rettifica inventariale: la giacenza contata sostituisce quella registrata. */
    ADJUSTMENT,
    /** Uscita verso un altro magazzino. */
    TRANSFER_OUT,
    /** Entrata da un altro magazzino. */
    TRANSFER_IN
}
