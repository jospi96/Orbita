package it.orbita.inventory.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.dto.ExportFile;
import it.orbita.inventory.dto.FromReorderRequest;
import it.orbita.inventory.dto.PurchaseOrderRequest;
import it.orbita.inventory.dto.PurchaseOrderResponse;
import it.orbita.inventory.dto.ReceiptRequest;
import it.orbita.inventory.model.PurchaseOrderStatus;

/** Ordini ai fornitori: bozza, invio, carico della merce arrivata (anche parziale), annullamento. */
public interface PurchaseOrderService {

    List<PurchaseOrderResponse> list(@Nullable PurchaseOrderStatus status);

    PurchaseOrderResponse get(UUID id);

    PurchaseOrderResponse create(PurchaseOrderRequest request);

    /** Modifica un ordine in bozza; le righe sostituiscono quelle esistenti. */
    PurchaseOrderResponse update(UUID id, PurchaseOrderRequest request);

    /** Bozza con le quantita' suggerite dal riordino per il fornitore. */
    PurchaseOrderResponse fromReorder(FromReorderRequest request);

    PurchaseOrderResponse send(UUID id);

    PurchaseOrderResponse cancel(UUID id);

    /** Carica in magazzino la merce arrivata, con costo, lotti e numeri di serie. */
    PurchaseOrderResponse receive(UUID id, ReceiptRequest request);

    /** File CSV dell'ordine nel formato scelto per il fornitore. */
    ExportFile exportCsv(UUID id);
}
