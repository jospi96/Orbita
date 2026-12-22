package it.orbita.workforce.model;

/** Stato di una richiesta di dotazione. */
public enum EquipmentRequestStatus {
    /** Aspetta il responsabile. */
    PENDING,
    /** Il responsabile ha detto si', ma la spesa supera il limite: aspetta l'amministratore. */
    ESCALATED,
    /** Da consegnare. */
    APPROVED,
    DELIVERED,
    REJECTED,
    CANCELLED;

    /** Vero finche' la richiesta non ha avuto un esito. */
    public boolean open() {
        return this == PENDING || this == ESCALATED || this == APPROVED;
    }
}
