package it.orbita.ecommerce.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

import it.orbita.ecommerce.model.OrderStatus;

/** Pubblicato quando il cliente conferma un ordine al checkout; {@code status} dice se e' gia' pagato. */
@Externalized("orbita.ecommerce.order-placed::#{tenantId()}")
public record OrderPlaced(UUID tenantId, UUID orderId, String number, OrderStatus status, String paymentMethod) {}
