package it.orbita.appearance.model;

/**
 * Template grafici disponibili. Il template decide la forma dell'interfaccia (layout, navigazione,
 * stile dei componenti); il tema ne decide colori e immagini. Ogni codice ha un'implementazione nel
 * registro dei template del frontend.
 */
public enum UiTemplate {
    PROFESSIONALE("Professionale", "Menu laterale con icone, più spazio ai dati, stile sobrio."),
    CLASSICO("Classico", "Barra in alto, contenuti centrati, schede con bordi morbidi.");

    private final String displayName;
    private final String description;

    UiTemplate(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }
}
