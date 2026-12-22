package it.orbita.workforce.model;

/** Motivo di un'assenza. Ferie e permessi scalano un saldo, gli altri no. */
public enum LeaveType {
    VACATION,
    PERMIT,
    SICKNESS,
    /** Congedo obbligatorio di maternita' o paternita', pagato dall'INPS. */
    MATERNITY,
    UNPAID,
    OTHER
}
