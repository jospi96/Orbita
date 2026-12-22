package it.orbita.payroll.model;

/** A che punto sono i cedolini di un mese. */
public enum MonthState {
    /** Si calcolano ogni volta con i dati di adesso. */
    OPEN,
    /** Bloccati: non cambiano piu'. */
    CLOSED,
    /** Bloccati e visibili ai dipendenti. */
    PUBLISHED
}
