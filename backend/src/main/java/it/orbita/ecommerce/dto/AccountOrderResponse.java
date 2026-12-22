package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.OrderStatus;

/**
 * Ordine nell'elenco dell'account; {@code token} apre la pagina dell'ordine.
 *
 * @param cancellableUntil fino a quando il cliente puo' annullarlo da solo; nullo se non puo'
 * @param returnable vero se si puo' ancora chiedere un reso
 * @param returnUntil ultimo momento per il reso; nullo se non si puo' o se la consegna non risulta ancora
 * @param url pagina dell'ordine sul sito dell'insegna; nulla se non ha un dominio
 */
public record AccountOrderResponse(
        String number,
        String token,
        OrderStatus status,
        @Nullable String statusName,
        Instant placedAt,
        BigDecimal total,
        String currency,
        int items,
        @Nullable Instant cancellableUntil,
        boolean returnable,
        @Nullable Instant returnUntil,
        @Nullable String url) {}
