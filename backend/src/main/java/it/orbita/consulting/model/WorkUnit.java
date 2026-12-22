package it.orbita.consulting.model;

/** Come si conta e si paga una riga di offerta o commessa. */
public enum WorkUnit {
    HOUR("ore"),
    DAY("giornate"),
    /** Canone: la quantita' sono i mesi. */
    MONTH("mesi"),
    /** Importo a corpo, legato a una consegna. */
    FIXED("a corpo");

    private final String label;

    WorkUnit(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
