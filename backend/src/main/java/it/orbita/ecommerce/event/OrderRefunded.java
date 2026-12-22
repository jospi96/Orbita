package it.orbita.ecommerce.event;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.modulith.events.Externalized;

/**
 * Pubblicato a ogni rimborso, anche parziale. La fatturazione ne ricava la nota di credito o il
 * corrispettivo negativo.
 *
 * @param amount importo reso, nella valuta dell'ordine
 */
@Externalized("orbita.ecommerce.order-refunded::#{tenantId()}")
public record OrderRefunded(UUID tenantId, UUID orderId, String number, UUID refundId, BigDecimal amount) {}
