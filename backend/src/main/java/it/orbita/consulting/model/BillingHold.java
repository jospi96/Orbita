package it.orbita.consulting.model;

/** Perche' delle ore approvate non si possono ancora fatturare. */
public enum BillingHold {
    /** Il cliente deve confermarle e nessuno gliel'ha chiesto, o sono cambiate dopo la richiesta. */
    CONFIRMATION_NEEDED,
    CONFIRMATION_PENDING,
    HOURS_DISPUTED
}
