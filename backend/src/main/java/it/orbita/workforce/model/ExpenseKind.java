package it.orbita.workforce.model;

/** Tipo di spesa. */
public enum ExpenseKind {
    MEALS,
    LODGING,
    /** Treno, aereo e altri mezzi di linea. */
    TRANSPORT,
    TAXI,
    /** Auto propria: si contano i chilometri. */
    CAR,
    PARKING,
    OTHER;

    /** Vero se in Italia il rimborso e' esente solo quando la spesa e' stata pagata con un mezzo tracciabile. */
    public boolean needsTraceablePayment() {
        return this == MEALS || this == LODGING || this == TAXI;
    }
}
