package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.OrderPageResponse;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.event.OrderCancelled;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.service.OrderAdminService;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.ReservationService;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantTransactions;

/** Ordini nel back office: incasso dei pagamenti differiti e annullo, anche automatico. */
@Service
@Transactional(readOnly = true)
class OrderAdminServiceImpl implements OrderAdminService {

    private static final Logger LOG = LoggerFactory.getLogger(OrderAdminServiceImpl.class);
    private static final int MAX_PAGE_SIZE = 100;

    private final ShopOrderRepository orders;
    private final ReservationService reservations;
    private final OrderViewServiceImpl views;
    private final OrderSettlementServiceImpl settlement;
    private final TenantTransactions transactions;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    OrderAdminServiceImpl(
            ShopOrderRepository orders,
            ReservationService reservations,
            OrderViewServiceImpl views,
            OrderSettlementServiceImpl settlement,
            TenantTransactions transactions,
            ApplicationEventPublisher events,
            Clock clock) {
        this.settlement = settlement;
        this.orders = orders;
        this.reservations = reservations;
        this.views = views;
        this.transactions = transactions;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public OrderPageResponse search(@Nullable OrderStatus status, @Nullable String q, int page, int size) {
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        Page<ShopOrder> result = orders.search(status, like, PageRequest.of(Math.max(page, 0), safeSize));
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
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE, "L'ordine " + order.getNumber() + " non e' in attesa di pagamento");
        }
        settlement.settlePaid(order);
        return views.toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse cancel(UUID id) {
        ShopOrder order = find(id);
        cancel(order, false);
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

    private void cancel(ShopOrder order, boolean automatic) {
        order.cancel(clock.instant());
        UUID reservationId = order.getReservationId();
        if (reservationId != null && reservations.get(reservationId).status() == ReservationStatus.ACTIVE) {
            reservations.release(reservationId);
        }
        events.publishEvent(new OrderCancelled(order.getTenantId(), order.getId(), order.getNumber(), automatic));
    }

    private ShopOrder find(UUID id) {
        return orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ordine", id));
    }
}
