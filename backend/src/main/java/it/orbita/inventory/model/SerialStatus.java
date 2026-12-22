package it.orbita.inventory.model;

/** Stato di un numero di serie. */
public enum SerialStatus {
    IN_STOCK,
    SOLD,
    /** In uso a una persona dell'azienda: puo' rientrare. */
    ASSIGNED,
    /** Perso o da buttare: non torna in magazzino. */
    RETIRED
}
