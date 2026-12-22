package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.event.OrderPaid;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.ReservationService;

/** Chiude il pagamento di un ordine: scarica la merce prenotata, segna l'ordine pagato e lo annuncia. */
@Service
class OrderSettlementServiceImpl {

    private final ReservationService reservations;
    private final SpecialOrderRequestServiceImpl specialOrders;
    private final ApplicationEventPublisher events;
    private final ShopMessageServiceImpl messages;
    private final Clock clock;

    OrderSettlementServiceImpl(
            ReservationService reservations,
            SpecialOrderRequestServiceImpl specialOrders,
            ApplicationEventPublisher events,
            ShopMessageServiceImpl messages,
            Clock clock) {
        this.messages = messages;
        this.reservations = reservations;
        this.specialOrders = specialOrders;
        this.events = events;
        this.clock = clock;
    }

    /** L'ordine deve aspettare l'incasso (anche alla consegna); va chiamato dentro una transazione. */
    void settlePaid(ShopOrder order) {
        settlePaid(order, clock.instant());
    }

    /** {@code paidAt}: quando ha pagato il cliente, che decide il giorno del corrispettivo. */
    void settlePaid(ShopOrder order, Instant paidAt) {
        UUID reservationId = order.getReservationId();
        Instant now = clock.instant();
        if (reservationId != null) {
            ReservationResponse reservation = reservations.get(reservationId);
            if (reservation.status() == ReservationStatus.ACTIVE) {
                if (!reservation.expiresAt().isAfter(now)) {
                    // Pagamento arrivato a ridosso della scadenza: la merce e' ancora dell'ordine.
                    reservations.extend(reservationId, now.plus(Duration.ofMinutes(5)));
                }
                reservations.confirm(reservationId, order.getNumber());
            }
        }
        order.markPaid(paidAt);
        specialOrders.request(order);
        events.publishEvent(new OrderPaid(order.getTenantId(), order.getId(), order.getNumber()));
        if (order.getStatus() == OrderStatus.PAID) {
            messages.order(order, "order.paid");
        }
    }
}
