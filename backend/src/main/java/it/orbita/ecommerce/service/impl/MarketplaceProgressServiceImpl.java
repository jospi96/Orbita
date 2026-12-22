package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.entity.MarketplaceOrigin;
import it.orbita.ecommerce.entity.OrderParcel;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.event.OrderShipped;
import it.orbita.ecommerce.model.OrderStatus;

/**
 * Porta l'ordine allo stato che ha sul marketplace: incassato, spedito, rimborsato o annullato. Ogni passo
 * gia' fatto si salta, anche se l'ha fatto l'operatore.
 */
@Service
class MarketplaceProgressServiceImpl {

    private static final Set<OrderStatus> TO_SHIP = Set.of(OrderStatus.PAID, OrderStatus.PROCESSING);
    private static final Set<OrderStatus> CANCELLABLE =
            Set.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID, OrderStatus.PROCESSING);

    private final OrderSettlementServiceImpl settlement;
    private final OrderAdminServiceImpl admin;
    private final OrderRefundServiceImpl refunds;
    private final ApplicationEventPublisher events;

    MarketplaceProgressServiceImpl(
            OrderSettlementServiceImpl settlement,
            OrderAdminServiceImpl admin,
            OrderRefundServiceImpl refunds,
            ApplicationEventPublisher events) {
        this.settlement = settlement;
        this.admin = admin;
        this.refunds = refunds;
        this.events = events;
    }

    /** Senza i dati per la fattura o il corrispettivo l'ordine resta in attesa. */
    void advance(ShopOrder order) {
        MarketplaceOrigin origin = Objects.requireNonNull(order.getMarketplace());
        Instant paidAt = origin.getPaidAt();
        if (paidAt != null && order.isAwaitingCollection() && order.isBillable()) {
            settlement.settlePaid(order, paidAt);
        }
        if (origin.getShippedAt() != null && TO_SHIP.contains(order.getStatus())) {
            order.ship(new OrderParcel(origin.getCarrier(), origin.getTrackingNumber(), null, origin.getShippedAt()));
            events.publishEvent(new OrderShipped(order.getTenantId(), order.getId(), order.getNumber()));
        }
        refundUpTo(order, origin.getRefunded(), "Rimborso fatto su " + origin.getName());
    }

    void cancel(ShopOrder order) {
        if (CANCELLABLE.contains(order.getStatus())) {
            admin.cancel(order, true);
        } else {
            // Gia' partito: la merce rientra con un reso, qui tornano solo i soldi.
            refundUpTo(
                    order,
                    order.getTotal(),
                    "Annullato su "
                            + Objects.requireNonNull(order.getMarketplace()).getName());
        }
    }

    /** Il canale comunica il totale reso: si registra solo quello che manca. */
    private void refundUpTo(ShopOrder order, BigDecimal refunded, String reason) {
        BigDecimal missing = refunded.subtract(order.getRefundedTotal()).min(order.getRefundable());
        if (missing.signum() > 0) {
            refunds.refund(order, missing, reason, null);
        }
    }
}
