package it.orbita.inventory.model;

/** Campi che si possono esportare nel file d'ordine per il fornitore, con l'intestazione proposta. */
public enum OrderExportField {
    ORDER_NUMBER("numero_ordine"),
    ORDER_DATE("data_ordine"),
    EXPECTED_ON("consegna_prevista"),
    WAREHOUSE("magazzino"),
    SUPPLIER_CODE("codice_fornitore"),
    VARIANT_CODE("codice_articolo"),
    BARCODE("codice_a_barre"),
    DESCRIPTION("descrizione"),
    QUANTITY("quantita"),
    UNIT_COST("prezzo_unitario"),
    LINE_TOTAL("totale_riga"),
    NOTE("note");

    private final String defaultHeader;

    OrderExportField(String defaultHeader) {
        this.defaultHeader = defaultHeader;
    }

    public String defaultHeader() {
        return defaultHeader;
    }
}
