package it.orbita.ecommerce.service.impl;

import java.io.Serial;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import it.orbita.ecommerce.entity.MarketplaceOrigin;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.ReservationService;
import it.orbita.shared.exception.BusinessRuleException;

/** Scarico della merce venduta sui marketplace: esce subito, perche' la vendita e' gia' fatta. */
@Service
class MarketplaceStockServiceImpl {

    private final ReservationService reservations;

    MarketplaceStockServiceImpl(ReservationService reservations) {
        this.reservations = reservations;
    }

    /** Merce insufficiente. La transazione e' da buttare: si rifa' tutto segnando lo scarico come mancante. */
    static final class StockUnavailable extends RuntimeException {

        @Serial
        private static final long serialVersionUID = 1L;

        StockUnavailable(BusinessRuleException cause) {
            super(cause.getMessage(), cause);
        }
    }

    /** Pezzi per variante; vuoto se la merce non parte dai magazzini dell'azienda. */
    static Map<UUID, Integer> quantities(ShopOrder order) {
        MarketplaceOrigin origin = Objects.requireNonNull(order.getMarketplace());
        Map<UUID, Integer> quantities = new LinkedHashMap<>();
        if (origin.isOwnStock()) {
            for (OrderLine line : order.getLines()) {
                if (line.getVariantId() != null) {
                    quantities.merge(line.getVariantId(), line.getQuantity(), Integer::sum);
                }
            }
        }
        return quantities;
    }

    void unload(ShopOrder order) {
        Map<UUID, Integer> quantities = quantities(order);
        if (!quantities.isEmpty()) {
            try {
                ReservationResponse reservation = reservations.reserve(new ReservationRequest(
                        "order:" + order.getNumber(),
                        quantities.entrySet().stream()
                                .map(e -> new ReservationLineRequest(e.getKey(), e.getValue()))
                                .toList()));
                reservations.confirm(reservation.id(), order.getNumber());
                order.linkReservation(reservation.id());
            } catch (BusinessRuleException e) {
                throw new StockUnavailable(e);
            }
        }
        order.stockMissing(false);
    }

    /** Rimette a posto la merce gia' uscita, prima di uno scarico diverso. */
    void giveBack(ShopOrder order, Map<UUID, Integer> quantities) {
        UUID reservationId = order.getReservationId();
        if (reservationId != null && reservations.get(reservationId).status() == ReservationStatus.CONFIRMED) {
            reservations.restock(
                    reservationId, order.getNumber(), quantities, null, "Corretto l'ordine " + order.getNumber());
            order.linkReservation(null);
        }
    }
}
