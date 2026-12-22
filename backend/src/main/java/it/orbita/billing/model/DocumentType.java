package it.orbita.billing.model;

/** Documenti fiscali emessi, con il loro codice nella fattura elettronica. */
public enum DocumentType {
    INVOICE("TD01", "Fattura"),
    CREDIT_NOTE("TD04", "Nota di credito");

    private final String code;
    private final String label;

    DocumentType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }
}
