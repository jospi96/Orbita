package it.orbita.consulting.model;

/** Stato delle ore di un mese. Quelle respinte tornano modificabili. */
public enum TimesheetStatus {
    DRAFT,
    SUBMITTED,
    APPROVED,
    REJECTED;

    public boolean editable() {
        return this == DRAFT || this == REJECTED;
    }
}
