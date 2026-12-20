package it.orbita.inventory.service;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.dto.ReorderResponse;

/**
 * Riordino: dalla media delle vendite nel periodo impostato calcola i giorni di copertura e la
 * quantita' da ordinare a ogni fornitore.
 */
public interface ReorderService {

    ReorderResponse report();

    /**
     * CSV del riordino di un fornitore, da mandargli: separatore punto e virgola, UTF-8 con BOM.
     *
     * @param supplierId nullo per le varianti senza fornitore
     */
    String csv(@Nullable UUID supplierId);
}
