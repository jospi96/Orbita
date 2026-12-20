package it.orbita.ecommerce.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Pubblicato quando un ordine si annulla prima della spedizione: la merce prenotata torna disponibile.
 *
 * @param automatic vero se annullato dal sistema, es. bonifico non arrivato entro la scadenza
 */
@Externalized("orbita.ecommerce.order-cancelled::#{tenantId()}")
public record OrderCancelled(UUID tenantId, UUID orderId, String number, boolean automatic) {}
