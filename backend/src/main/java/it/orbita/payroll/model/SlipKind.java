package it.orbita.payroll.model;

/** Mensilita' a cui si riferisce il cedolino. */
public enum SlipKind {
    ORDINARY("Mensilità"),
    THIRTEENTH("Tredicesima"),
    FOURTEENTH("Quattordicesima");

    private final String label;

    SlipKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
