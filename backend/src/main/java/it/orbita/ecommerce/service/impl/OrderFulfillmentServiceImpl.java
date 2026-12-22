package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.CustomOrderStatusRepository;
import it.orbita.ecommerce.dao.OrderRefundRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.OrderGapsResponse;
import it.orbita.ecommerce.dto.OrderHistoryResponse;
import it.orbita.ecommerce.dto.OrderManagementResponse;
import it.orbita.ecommerce.dto.OrderRefundResponse;
import it.orbita.ecommerce.dto.OrderStep;
import it.orbita.ecommerce.dto.OrderStepRequest;
import it.orbita.ecommerce.dto.PickingListResponse;
import it.orbita.ecommerce.dto.SerialSwapRequest;
import it.orbita.ecommerce.dto.ShipmentRequest;
import it.orbita.ecommerce.entity.CustomOrderStatus;
import it.orbita.ecommerce.entity.OrderParcel;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.event.OrderShipped;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.service.OrderFulfillmentService;
import it.orbita.inventory.service.StockService;
import it.orbita.shared.activity.ActivityRecorded;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

/** Evasione degli ordini nel back office. */
@Service
@Transactional(readOnly = true)
class OrderFulfillmentServiceImpl implements OrderFulfillmentService {

    private static final Set<OrderStatus> TO_PREPARE = Set.of(OrderStatus.PAID, OrderStatus.PROCESSING);

    private final ShopOrderRepository orders;
    private final CustomOrderStatusRepository statuses;
    private final OrderRefundRepository refundHistory;
    private final OrderViewServiceImpl views;
    private final OrderRefundServiceImpl refunds;
    private final OrderSettlementServiceImpl settlement;
    private final ShopReturnServiceImpl returns;
    private final ShopMessageServiceImpl messages;
    private final StockService stock;
    private final OrderPickingServiceImpl picking;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @SuppressWarnings("java:S107") // coordina ordine, magazzino, rimborsi e avvisi
    OrderFulfillmentServiceImpl(
            ShopOrderRepository orders,
            CustomOrderStatusRepository statuses,
            OrderRefundRepository refundHistory,
            OrderViewServiceImpl views,
            OrderRefundServiceImpl refunds,
            OrderSettlementServiceImpl settlement,
            ShopReturnServiceImpl returns,
            ShopMessageServiceImpl messages,
            StockService stock,
            OrderPickingServiceImpl picking,
            ApplicationEventPublisher events,
            Clock clock) {
        this.orders = orders;
        this.statuses = statuses;
        this.refundHistory = refundHistory;
        this.views = views;
        this.refunds = refunds;
        this.settlement = settlement;
        this.returns = returns;
        this.messages = messages;
        this.stock = stock;
        this.picking = picking;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public OrderManagementResponse get(UUID orderId) {
        return toResponse(find(orderId));
    }

    @Override
    @Transactional
    public OrderManagementResponse advance(UUID orderId, OrderStepRequest request) {
        ShopOrder order = find(orderId);
        switch (request.step()) {
            case START_PROCESSING -> order.startProcessing(clock.instant());
            case READY_FOR_PICKUP -> {
                order.readyForPickup(clock.instant());
                messages.order(
                        order, "order.ready", order.getPickupPointName() == null ? "" : order.getPickupPointName());
            }
            case DELIVERED -> {
                if (request.paymentReceived() && order.isAwaitingCollection()) {
                    settlement.settlePaid(order);
                }
                order.deliver(clock.instant());
            }
            default -> throw new IllegalArgumentException("Passo sconosciuto: " + request.step());
        }
        events.publishEvent(new ActivityRecorded(
                "ORDER_ADVANCED",
                "Ordine " + order.getNumber() + ": " + stepName(request.step()),
                order.getTenantId()));
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderManagementResponse ship(UUID orderId, ShipmentRequest request) {
        ShopOrder order = find(orderId);
        OrderParcel parcel = new OrderParcel(
                Strings.trimToNull(request.carrier()),
                Strings.trimToNull(request.trackingNumber()),
                Strings.trimToNull(request.trackingUrl()),
                clock.instant());
        boolean first = order.getStatus() != OrderStatus.SHIPPED;
        order.ship(parcel);
        if (first) {
            events.publishEvent(new OrderShipped(order.getTenantId(), order.getId(), order.getNumber()));
        }
        messages.order(
                order,
                "order.shipped",
                parcel.getCarrier() == null
                        ? ""
                        : ShopMessageServiceImpl.text(order, "order.shipped.carrier", parcel.getCarrier()),
                parcel.getTrackingNumber() == null
                        ? ""
                        : ShopMessageServiceImpl.text(order, "order.shipped.tracking", parcel.getTrackingNumber()),
                parcel.getTrackingUrl() == null ? "" : parcel.getTrackingUrl());
        events.publishEvent(
                new ActivityRecorded("ORDER_SHIPPED", "Ordine " + order.getNumber() + " spedito", order.getTenantId()));
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderManagementResponse changeCustomStatus(UUID orderId, @Nullable UUID statusId) {
        ShopOrder order = find(orderId);
        CustomOrderStatus status = statusId == null
                ? null
                : statuses.findById(statusId)
                        .filter(CustomOrderStatus::isActive)
                        .orElseThrow(() -> new ResourceNotFoundException("Stato", statusId));
        order.applyCustomStatus(status, clock.instant());
        events.publishEvent(new ActivityRecorded(
                "ORDER_STATUS_CHANGED",
                "Ordine " + order.getNumber() + ": stato personalizzato "
                        + (status == null ? "tolto" : status.getName()),
                order.getTenantId()));
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderManagementResponse addNote(UUID orderId, String note) {
        ShopOrder order = find(orderId);
        order.addNote(note.trim(), clock.instant());
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderManagementResponse swapSerial(UUID orderId, SerialSwapRequest request) {
        ShopOrder order = find(orderId);
        if (!TO_PREPARE.contains(order.getStatus())) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE, "Il pezzo si cambia solo prima di spedire o consegnare");
        }
        stock.swapSoldSerial(order.getNumber(), request.variantId(), request.current(), request.replacement());
        order.addNote("Pezzo " + request.current() + " cambiato con " + request.replacement(), clock.instant());
        events.publishEvent(new ActivityRecorded(
                "ORDER_SERIAL_CHANGED",
                "Ordine " + order.getNumber() + ": pezzo " + request.current() + " cambiato con "
                        + request.replacement(),
                order.getTenantId()));
        return toResponse(order);
    }

    @Override
    public PickingListResponse pickingList(List<UUID> orderIds) {
        List<ShopOrder> selected = orderIds.isEmpty()
                ? orders.findByStatusInOrderByPlacedAtAsc(TO_PREPARE)
                : orders.findAllById(orderIds).stream()
                        .sorted(Comparator.comparing(ShopOrder::getPlacedAt))
                        .toList();
        return picking.list(selected);
    }

    private ShopOrder find(UUID id) {
        return orders.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ordine", id));
    }

    private OrderManagementResponse toResponse(ShopOrder order) {
        return new OrderManagementResponse(
                views.toResponse(order),
                order.getRefundable(),
                refunds.isAutomatic(order),
                order.isAwaitingCollection(),
                order.getCustomStatusId(),
                statuses.findAllByOrderByPositionAscNameAsc().stream()
                        .filter(status -> status.isActive() && status.getBaseStatus() == order.getStatus())
                        .map(OrderSettingsServiceImpl::toDto)
                        .toList(),
                order.getHistory().stream()
                        .map(entry -> new OrderHistoryResponse(
                                entry.getOccurredAt(), entry.getStatus(), entry.getDescription()))
                        .toList(),
                refundHistory.findByOrderIdOrderByRefundedAtAsc(order.getId()).stream()
                        .map(refund -> new OrderRefundResponse(
                                refund.getId(),
                                refund.getReturnId(),
                                refund.getAmount(),
                                refund.getReason(),
                                refund.getProvider(),
                                refund.getProviderReference(),
                                refund.getRefundedAt()))
                        .toList(),
                returns.ofOrder(order),
                picking.serials(order, TO_PREPARE.contains(order.getStatus())),
                order.getMarketplace() == null
                        ? null
                        : new OrderGapsResponse(
                                order.getMarketplace().getPaidAt() != null, order.getGaps(), order.isBillable()));
    }

    private static String stepName(OrderStep step) {
        return switch (step) {
            case START_PROCESSING -> "in preparazione";
            case READY_FOR_PICKUP -> "pronto per il ritiro";
            case DELIVERED -> "consegnato";
        };
    }
}
