package it.orbita.workforce.model;

/** Stato di un'assenza. */
public enum AbsenceStatus {
    PENDING,
    APPROVED,
    REJECTED,
    CANCELLED;

    /** Vero se occupa i suoi giorni, anche in attesa di risposta. */
    public boolean holdsDays() {
        return this == PENDING || this == APPROVED;
    }
}
