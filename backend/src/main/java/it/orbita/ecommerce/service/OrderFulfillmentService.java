package it.orbita.ecommerce.service;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.OrderManagementResponse;
import it.orbita.ecommerce.dto.OrderStepRequest;
import it.orbita.ecommerce.dto.PickingListResponse;
import it.orbita.ecommerce.dto.SerialSwapRequest;
import it.orbita.ecommerce.dto.ShipmentRequest;

/** Evasione degli ordini nel back office: preparazione, spedizione, ritiro, consegna e note. */
public interface OrderFulfillmentService {

    /** Ordine con lo storico, i rimborsi, i resi e quello che ci si puo' fare. */
    OrderManagementResponse get(UUID orderId);

    OrderManagementResponse advance(UUID orderId, OrderStepRequest request);

    /** Aggiunge un collo; il primo porta l'ordine in "spedito" e avvisa il cliente. */
    OrderManagementResponse ship(UUID orderId, ShipmentRequest request);

    OrderManagementResponse changeCustomStatus(UUID orderId, @Nullable UUID statusId);

    OrderManagementResponse addNote(UUID orderId, String note);

    /** Consegna un altro pezzo al posto di quello assegnato in automatico, prima della spedizione. */
    OrderManagementResponse swapSerial(UUID orderId, SerialSwapRequest request);

    /** Merce da prelevare per gli ordini indicati, o per tutti quelli da preparare se la lista e' vuota. */
    PickingListResponse pickingList(List<UUID> orderIds);
}
