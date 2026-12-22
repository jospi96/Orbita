package it.orbita.ecommerce.event;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.events.Externalized;

import it.orbita.ecommerce.model.OrderStatus;

/**
 * Pubblicato quando il cliente conferma un ordine al checkout; {@code status} dice se e' gia' pagato.
 *
 * @param cartId carrello da cui e' nato, nullo se l'ordine viene da un preventivo
 */
@Externalized("orbita.ecommerce.order-placed::#{tenantId()}")
public record OrderPlaced(
        UUID tenantId,
        UUID orderId,
        String number,
        OrderStatus status,
        String paymentMethod,
        @Nullable UUID cartId) {}
