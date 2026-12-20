package it.orbita.inventory.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.dto.OrderFormatRequest;
import it.orbita.inventory.dto.OrderFormatResponse;
import it.orbita.inventory.dto.SupplierItemRequest;
import it.orbita.inventory.dto.SupplierItemResponse;
import it.orbita.inventory.dto.SupplierRequest;
import it.orbita.inventory.dto.SupplierResponse;

/** Fornitori e articoli che vendono, con codice, prezzo d'acquisto e giorni di consegna. */
public interface SupplierService {

    List<SupplierResponse> list();

    SupplierResponse create(SupplierRequest request);

    SupplierResponse update(UUID id, SupplierRequest request);

    /** Articoli di un fornitore o di una variante (almeno uno dei due filtri). */
    List<SupplierItemResponse> items(@Nullable UUID supplierId, @Nullable UUID variantId);

    /** Crea o aggiorna l'articolo del fornitore per la variante. */
    SupplierItemResponse saveItem(SupplierItemRequest request);

    void deleteItem(UUID id);

    /** Formato del file d'ordine del fornitore, o quello predefinito se non e' stato scelto. */
    OrderFormatResponse orderFormat(UUID supplierId);

    OrderFormatResponse saveOrderFormat(UUID supplierId, OrderFormatRequest request);
}
