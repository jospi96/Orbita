package it.orbita.inventory.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Pubblicato quando cambia la merce di una variante: un movimento, una prenotazione o il suo rilascio.
 * Una prenotazione che scade da sola non lo pubblica.
 */
@Externalized("orbita.inventory.stock-changed::#{tenantId()}")
public record StockChanged(UUID tenantId, UUID variantId) {}
