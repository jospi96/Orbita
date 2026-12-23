package it.orbita.payroll.model;

/** Su cosa si calcolano le percentuali dei contributi al fondo pensione. */
public enum PensionBase {
    /** Paga base del contratto, senza scatti e superminimo. */
    BASE_PAY,
    /** Tutta la retribuzione che conta per il TFR. */
    SEVERANCE_PAY
}
