package it.orbita.workforce.model;

/** Che cosa si chiede o si ha in uso. */
public enum EquipmentKind {
    /** Articolo del catalogo, preso dal magazzino. */
    HARDWARE,
    /** Un posto di una licenza. */
    LICENSE,
    /** Descritto a parole: una richiesta libera, o un oggetto che non e' a magazzino. */
    OTHER
}
