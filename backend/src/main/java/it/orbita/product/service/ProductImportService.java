package it.orbita.product.service;

import it.orbita.product.dto.ImportReportResponse;

/**
 * Import del catalogo da CSV: una riga per variante, i dati del prodotto ripetuti sulle sue righe.
 * Marchi, valori degli attributi e categorie mancanti vengono creati.
 */
public interface ProductImportService {

    /** Simula l'import e riporta cosa cambierebbe e gli errori, senza salvare nulla. */
    ImportReportResponse preview(byte[] csv);

    /** Applica l'import solo se nessuna riga ha errori; altrimenti non salva nulla. */
    ImportReportResponse apply(byte[] csv);
}
