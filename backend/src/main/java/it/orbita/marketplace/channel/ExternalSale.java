package it.orbita.marketplace.channel;

import java.time.Instant;

/** Riga di un ordine fatto su un marketplace. */
public record ExternalSale(
        String orderId, String lineId, String sku, int quantity, Instant orderedAt, boolean cancelled) {}
