package it.orbita.workforce.model;

/** Motivo di un'assenza. Ferie e permessi scalano un saldo, gli altri no. */
public enum LeaveType {
    VACATION("Ferie"),
    PERMIT("Permessi"),
    SICKNESS("Malattia"),
    /** Congedo obbligatorio di maternita' o paternita', pagato dall'INPS. */
    MATERNITY("Maternità"),
    UNPAID("Non retribuite"),
    OTHER("Altre assenze");

    private final String label;

    LeaveType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
