package it.orbita.workforce.model;

/** Dove si va: decide indennita' e limiti esenti. */
public enum TripArea {
    /** Spese senza trasferta. */
    NONE,
    /** Nel Comune della sede di lavoro: indennita', vitto e alloggio sono tassati. */
    SAME_TOWN,
    ITALY,
    ABROAD
}
