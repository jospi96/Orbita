package it.orbita.shared.table;

/** Tipo dei valori di una colonna: decide allineamento e formato. */
public enum ColumnKind {
    TEXT,
    INTEGER,
    /** Ore con due decimali. */
    HOURS,
    /** Euro con due decimali. */
    MONEY,
    /** Percentuale gia' moltiplicata per cento, con un decimale. */
    PERCENT,
    /** Data {@code yyyy-MM-dd}. */
    DATE
}
