package it.orbita.ecommerce.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/** Pubblicato quando un ordine parte: al primo collo spedito. */
@Externalized("orbita.ecommerce.order-shipped::#{tenantId()}")
public record OrderShipped(UUID tenantId, UUID orderId, String number) {}
