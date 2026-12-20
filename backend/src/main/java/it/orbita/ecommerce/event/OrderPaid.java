package it.orbita.ecommerce.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/** Pubblicato quando il pagamento di un ordine e' confermato: la merce e' scaricata dal magazzino. */
@Externalized("orbita.ecommerce.order-paid::#{tenantId()}")
public record OrderPaid(UUID tenantId, UUID orderId, String number) {}
