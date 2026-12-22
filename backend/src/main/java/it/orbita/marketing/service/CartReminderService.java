package it.orbita.marketing.service;

import java.util.UUID;

import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.marketing.dto.CartReminderPageResponse;

/** Promemoria dei carrelli abbandonati. */
public interface CartReminderService {

    CartReminderPageResponse search(int page, int size);

    /** Manda i promemoria di tutte le aziende che li hanno attivati; restituisce quanti. */
    int sendDue();

    /** Un ordine nato da un carrello ricordato conta come recuperato. */
    void orderPlaced(OrderPlaced event);

    void orderCancelled(UUID tenantId, UUID orderId);
}
