package it.orbita.inventory.event;

import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Pubblicato quando la disponibilita' online di una variante scende alla soglia di riordino o sotto.
 *
 * @param available pezzi vendibili online dopo il movimento (onHand meno prenotati)
 */
@Externalized("orbita.inventory.stock-low::#{tenantId()}")
public record StockLow(UUID tenantId, UUID variantId, int available, int threshold) {}
