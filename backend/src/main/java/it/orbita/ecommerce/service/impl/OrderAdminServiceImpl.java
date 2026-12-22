package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.QuoteRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.OrderPageResponse;
import it.orbita.ecommerce.dto.OrderQuery;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.event.OrderCancelled;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.ReservationService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.shared.util.Strings;

/** Ordini nel back office: incasso dei pagamenti differiti e annullo, anche automatico. */
@Service
@Transactional(readOnly = true)
class OrderAdminServiceImpl implements OrderAdminService {

    private static final Logger LOG = LoggerFactory.getLogger(OrderAdminServiceImpl.class);
    private static final int MAX_PAGE_SIZE = 100;

    private final ShopOrderRepository orders;
    private final ReservationService reservations;
    private final SpecialOrderRequestServiceImpl specialOrders;
    private final QuoteRepository quotes;
    private final OrderViewServiceImpl views;
    private final OrderSettlementServiceImpl settlement;
    private final OrderRefundServiceImpl refunds;
    private final ShopMessageServiceImpl messages;
    private final TenantTransactions transactions;
    private final ApplicationEventPublisher events;
    private final ActivityLog activities;
    private final Clock clock;

    OrderAdminServiceImpl(
            ShopOrderRepository orders,
            ReservationService reservations,
            SpecialOrderRequestServiceImpl specialOrders,
            QuoteRepository quotes,
            OrderViewServiceImpl views,
            OrderSettlementServiceImpl settlement,
            OrderRefundServiceImpl refunds,
            ShopMessageServiceImpl messages,
            TenantTransactions transactions,
            ApplicationEventPublisher events,
            ActivityLog activities,
            Clock clock) {
        this.settlement = settlement;
        this.refunds = refunds;
        this.messages = messages;
        this.orders = orders;
        this.reservations = reservations;
        this.specialOrders = specialOrders;
        this.quotes = quotes;
        this.views = views;
        this.transactions = transactions;
        this.events = events;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public OrderPageResponse search(OrderQuery query, int page, int size) {
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        String text = Strings.trimToNull(query.text());
        Page<ShopOrder> result = orders.search(
                query.status(),
                text == null ? null : "%" + text.toLowerCase(Locale.ROOT) + "%",
                query.channel(),
                Strings.trimToNull(query.marketplace()),
                query.toComplete(),
                PageRequest.of(Math.max(page, 0), safeSize));
        return new OrderPageResponse(
                result.getContent().stream().map(views::toSummary).toList(),
                result.getTotalElements(),
                result.getNumber(),
                safeSize);
    }

    @Override
    public OrderResponse get(UUID id) {
        return views.toResponse(find(id));
    }

    @Override
    @Transactional
    public OrderResponse markPaid(UUID id) {
        ShopOrder order = find(id);
        settlement.settlePaid(order);
        activities.record("ORDER_PAID", "Ordine " + order.getNumber() + " segnato come pagato");
        return views.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse cancel(UUID id) {
        ShopOrder order = refunds.lock(id);
        cancel(order, false);
        activities.record("ORDER_CANCELLED", "Ordine " + order.getNumber() + " annullato");
        return views.toResponse(order);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int cancelOverdue() {
        Instant now = clock.instant();
        List<Object[]> overdue = transactions.acrossTenants(() -> orders.overdue(now));
        int cancelled = 0;
        for (Object[] row : overdue) {
            UUID tenantId = (UUID) row[0];
            UUID orderId = (UUID) row[1];
            try {
                transactions.inTenant(tenantId, () -> {
                    orders.findById(orderId).ifPresent(order -> cancel(order, true));
                    return null;
                });
                cancelled++;
            } catch (RuntimeException e) {
                LOG.warn("Annullo automatico dell'ordine {} non riuscito: {}", orderId, e.getMessage());
            }
        }
        return cancelled;
    }

    void cancel(ShopOrder order, boolean automatic) {
        order.cancel(clock.instant());
        UUID reservationId = order.getReservationId();
        if (reservationId != null) {
            ReservationStatus reserved = reservations.get(reservationId).status();
            if (reserved == ReservationStatus.ACTIVE) {
                reservations.release(reservationId);
            } else if (reserved == ReservationStatus.CONFIRMED) {
                restock(order, reservationId);
            }
        }
        specialOrders.withdraw(order);
        if (order.getPaidAt() == null && order.getQuoteId() != null) {
            quotes.lockById(order.getQuoteId()).ifPresent(quote -> quote.reopen(order.getId()));
        }
        if (order.getRefundable().signum() > 0) {
            refunds.refund(order, order.getRefundable(), "Ordine annullato", null);
        }
        events.publishEvent(new OrderCancelled(order.getTenantId(), order.getId(), order.getNumber(), automatic));
        messages.order(order, "order.cancelled");
    }

    /** Merce gia' scaricata per un ordine mai partito: torna dov'era. */
    private void restock(ShopOrder order, UUID reservationId) {
        Map<UUID, Integer> quantities = new HashMap<>();
        order.getLines().stream()
                .filter(line -> line.getVariantId() != null)
                .forEach(line -> quantities.merge(line.getVariantId(), line.getQuantity(), Integer::sum));
        reservations.restock(
                reservationId, order.getNumber(), quantities, null, "Annullato l'ordine " + order.getNumber());
    }

    private ShopOrder find(UUID id) {
        return orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ordine", id));
    }
}
