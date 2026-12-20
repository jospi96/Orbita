package it.orbita.ecommerce.dto;

import java.time.Instant;
import java.util.List;

/**
 * Checkout aperto: la merce e' prenotata fino a {@code expiresAt} (il timer del cliente).
 *
 * @param shipments magazzini da cui parte la merce: piu' di uno vuol dire spedizioni divise
 * @param chargeSplitShipments se le spedizioni in piu' si pagano (va detto al cliente prima di pagare)
 * @param needsDelivery falso se il carrello contiene solo prodotti virtuali
 * @param countries paesi in cui si spedisce; con {@code anyCountry} si spedisce anche altrove
 */
public record CheckoutResponse(
        Instant expiresAt,
        int shipments,
        boolean chargeSplitShipments,
        boolean needsDelivery,
        List<String> countries,
        boolean anyCountry,
        List<PickupOption> pickupPoints,
        List<PaymentOption> paymentMethods,
        ShopCart cart) {}
