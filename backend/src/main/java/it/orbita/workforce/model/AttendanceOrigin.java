package it.orbita.workforce.model;

/** Da dove vengono le ore lavorate di un mese. */
public enum AttendanceOrigin {
    /** Scritte e approvate. */
    APPROVED,
    /** Scritte ma non ancora approvate: valgono quelle del calendario. */
    WAITING,
    /** Nessuna ora scritta: presente come da calendario, tolte le assenze. */
    CALENDAR
}
