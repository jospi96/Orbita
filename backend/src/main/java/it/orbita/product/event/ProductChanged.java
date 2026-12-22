package it.orbita.product.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/** Pubblicato quando si crea o cambia un prodotto: scheda, stato, varianti o prezzi. */
@Externalized("orbita.product.product-changed::#{tenantId()}")
public record ProductChanged(UUID tenantId, UUID productId) {}
