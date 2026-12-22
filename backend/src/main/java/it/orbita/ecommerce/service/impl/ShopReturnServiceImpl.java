package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.ShopReturnRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dto.RefundRequest;
import it.orbita.ecommerce.dto.ReturnDecisionRequest;
import it.orbita.ecommerce.dto.ReturnOptionsResponse;
import it.orbita.ecommerce.dto.ReturnReceiptRequest;
import it.orbita.ecommerce.dto.ReturnRequest;
import it.orbita.ecommerce.dto.ShopReturnPageResponse;
import it.orbita.ecommerce.dto.ShopReturnResponse;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.ReturnLine;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.ShopReturn;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.model.ReturnStatus;
import it.orbita.ecommerce.service.ShopReturnService;
import it.orbita.inventory.service.ReservationService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

/** Resi degli ordini, dalla richiesta del cliente al rimborso. */
@Service
@Transactional(readOnly = true)
class ShopReturnServiceImpl implements ShopReturnService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ShopReturnRepository returns;
    private final ShopOrderRepository orders;
    private final ShopSettingsRepository settings;
    private final ShopNumberServiceImpl numbers;
    private final ShopSupportServiceImpl support;
    private final ReservationService reservations;
    private final OrderRefundServiceImpl refunds;
    private final ShopMessageServiceImpl messages;
    private final ActivityLog activities;
    private final Clock clock;

    ShopReturnServiceImpl(
            ShopReturnRepository returns,
            ShopOrderRepository orders,
            ShopSettingsRepository settings,
            ShopNumberServiceImpl numbers,
            ShopSupportServiceImpl support,
            ReservationService reservations,
            OrderRefundServiceImpl refunds,
            ShopMessageServiceImpl messages,
            ActivityLog activities,
            Clock clock) {
        this.returns = returns;
        this.orders = orders;
        this.settings = settings;
        this.numbers = numbers;
        this.support = support;
        this.reservations = reservations;
        this.refunds = refunds;
        this.messages = messages;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public ReturnOptionsResponse options(String domain, String orderToken) {
        ShopOrder order = orders.findByToken(orderToken)
                .filter(found -> belongs(found, domain))
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", "***"));
        return options(order);
    }

    @Override
    @Transactional
    public ReturnOptionsResponse request(String domain, String orderToken, ReturnRequest request) {
        // Ordine bloccato: due richieste insieme non devono rendere piu' pezzi di quelli comprati.
        ShopOrder order = orders.lockByToken(orderToken)
                .filter(found -> belongs(found, domain))
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", "***"));
        ShopSettings current = settings();
        if (!isAllowed(order, current)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.RETURN_NOT_ALLOWED, "Per questo ordine non si puo' piu' chiedere il reso");
        }
        Map<Integer, Integer> wanted = new TreeMap<>();
        request.lines().forEach(line -> wanted.merge(line.orderLine(), line.quantity(), Integer::sum));
        Map<Integer, Integer> left = returnable(order);
        List<ReturnLine> lines = new ArrayList<>();
        wanted.forEach((position, quantity) -> {
            if (quantity > left.getOrDefault(position, 0)) {
                throw new BusinessRuleException(
                        EcommerceErrorCode.RETURN_NOT_ALLOWED, "Hai indicato piu' pezzi di quelli che puoi rendere");
            }
            lines.add(new ReturnLine(position, order.getLines().get(position).getVariantId(), quantity));
        });
        ShopReturn created = returns.save(new ShopReturn(
                numbers.nextReturn(),
                order.getId(),
                request.reason(),
                Strings.trimToNull(request.note()),
                lines,
                clock.instant()));
        order.addNote("Richiesto il reso " + created.getNumber(), clock.instant());
        messages.order(order, "return.requested");
        return options(order);
    }

    @Override
    public ShopReturnPageResponse search(@Nullable ReturnStatus status, int page, int size) {
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Page<ShopReturn> found = returns.search(status, PageRequest.of(Math.max(page, 0), safeSize));
        return new ShopReturnPageResponse(
                found.getContent().stream().map(this::toResponse).toList(),
                found.getTotalElements(),
                found.getNumber(),
                safeSize);
    }

    @Override
    @Transactional
    public ShopReturnResponse decide(UUID id, ReturnDecisionRequest request) {
        ShopReturn item = find(id);
        ShopOrder order = order(item);
        Instant now = clock.instant();
        String note = Strings.trimToNull(request.note());
        if (request.approved()) {
            item.approve(note, now);
            String instructions = settings().getReturnInstructions();
            messages.order(
                    order, "return.approved", instructions == null ? "" : instructions, note == null ? "" : note);
        } else {
            item.reject(note, now);
            messages.order(order, "return.rejected", note == null ? "" : note);
        }
        order.addNote((request.approved() ? "Approvato" : "Rifiutato") + " il reso " + item.getNumber(), now);
        activities.record(
                "RETURN_DECIDED", "Reso " + item.getNumber() + (request.approved() ? " approvato" : " rifiutato"));
        return toResponse(item, order);
    }

    @Override
    @Transactional
    public ShopReturnResponse receive(UUID id, ReturnReceiptRequest request) {
        ShopReturn item = find(id);
        ShopOrder order = order(item);
        Instant now = clock.instant();
        item.receive(request.restock() == null ? Map.of() : request.restock(), now);
        Map<UUID, Integer> quantities = new HashMap<>();
        item.getLines().stream()
                .filter(line -> line.getRestockQuantity() > 0 && line.getVariantId() != null)
                .forEach(line -> quantities.merge(line.getVariantId(), line.getRestockQuantity(), Integer::sum));
        if (!quantities.isEmpty() && order.getReservationId() != null) {
            reservations.restock(
                    order.getReservationId(),
                    order.getNumber(),
                    quantities,
                    request.warehouseId(),
                    "Reso " + item.getNumber());
        }
        order.addNote("Rientrata la merce del reso " + item.getNumber(), now);
        activities.record("RETURN_RECEIVED", "Rientrata la merce del reso " + item.getNumber());
        return toResponse(item, order);
    }

    @Override
    @Transactional
    public ShopReturnResponse refund(UUID id, RefundRequest request) {
        ShopReturn item = find(id);
        ShopOrder order = refunds.lock(item.getOrderId());
        item.markRefunded(clock.instant());
        String reason = request.reason() == null ? "Reso " + item.getNumber() : request.reason();
        refunds.refund(order, request.amount(), reason, item.getId());
        refunds.messages(order.getId(), request.amount());
        return toResponse(item, order);
    }

    List<ShopReturnResponse> ofOrder(ShopOrder order) {
        return returns.findByOrderIdOrderByRequestedAtAsc(order.getId()).stream()
                .map(item -> toResponse(item, order))
                .toList();
    }

    /** Vero se l'ordine ha ancora pezzi da rendere e i giorni non sono passati. */
    boolean isReturnable(ShopOrder order) {
        return isAllowed(order, settings())
                && returnable(order).values().stream().anyMatch(left -> left > 0);
    }

    @Nullable
    Instant returnUntil(ShopOrder order) {
        return deadline(order, settings());
    }

    // --- regole --------------------------------------------------------------------------------

    private ReturnOptionsResponse options(ShopOrder order) {
        ShopSettings current = settings();
        List<ReturnOptionsResponse.ReturnableLine> lines = new ArrayList<>();
        boolean allowed = isAllowed(order, current);
        if (allowed) {
            returnable(order).forEach((position, quantity) -> {
                OrderLine line = order.getLines().get(position);
                if (quantity > 0) {
                    lines.add(new ReturnOptionsResponse.ReturnableLine(
                            position, line.getTitle(), line.getLabel(), quantity));
                }
            });
        }
        return new ReturnOptionsResponse(
                allowed && !lines.isEmpty(),
                deadline(order, current),
                current.getReturnInstructions(),
                lines,
                ofOrder(order));
    }

    private boolean isAllowed(ShopOrder order, ShopSettings current) {
        Instant until = deadline(order, current);
        return current.isReturnsEnabled()
                && order.getDeliveryMethod() != DeliveryMethod.NONE
                && (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED)
                && (until == null || until.isAfter(clock.instant()));
    }

    /** I giorni partono dalla consegna; finche' non risulta consegnato non c'e' scadenza. */
    private static @Nullable Instant deadline(ShopOrder order, ShopSettings current) {
        return order.getDeliveredAt() == null
                ? null
                : order.getDeliveredAt().plus(Duration.ofDays(current.getReturnDays()));
    }

    /** Pezzi ancora da rendere per posizione della riga, tolti quelli dei resi non rifiutati. */
    private Map<Integer, Integer> returnable(ShopOrder order) {
        Map<Integer, Integer> left = new TreeMap<>();
        List<OrderLine> lines = order.getLines();
        for (int i = 0; i < lines.size(); i++) {
            left.put(i, lines.get(i).getQuantity());
        }
        returns.findByOrderIdOrderByRequestedAtAsc(order.getId()).stream()
                .filter(item -> item.getStatus() != ReturnStatus.REJECTED)
                .flatMap(item -> item.getLines().stream())
                .forEach(line -> left.merge(line.getOrderLine(), -line.getQuantity(), Integer::sum));
        return left;
    }

    /**
     * Rimborso proposto: il prezzo pagato per i pezzi resi, tolta la loro parte di sconto. Se si rende
     * tutto l'ordine, e l'azienda lo prevede, c'e' anche la spedizione.
     */
    private BigDecimal suggestedRefund(ShopReturn item, ShopOrder order) {
        OrderTotals totals = order.getTotals();
        BigDecimal gross = BigDecimal.ZERO;
        int pieces = 0;
        for (ReturnLine line : item.getLines()) {
            OrderLine bought = order.getLines().get(line.getOrderLine());
            gross = gross.add(bought.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity())));
            pieces += line.getQuantity();
        }
        BigDecimal paid = totals.getSubtotal().signum() == 0
                ? BigDecimal.ZERO
                : gross.multiply(totals.getSubtotal().subtract(totals.getDiscount()))
                        .divide(totals.getSubtotal(), 2, RoundingMode.HALF_UP);
        int bought = order.getLines().stream().mapToInt(OrderLine::getQuantity).sum();
        if (pieces == bought && settings().isRefundShipping()) {
            paid = paid.add(totals.getShipping());
        }
        return paid.min(order.getRefundable());
    }

    // --- supporto ------------------------------------------------------------------------------

    private boolean belongs(ShopOrder order, String domain) {
        return order.getStorefrontId().equals(support.storefront(domain).getId());
    }

    private ShopSettings settings() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
    }

    private ShopReturn find(UUID id) {
        return returns.findById(id).orElseThrow(() -> new ResourceNotFoundException("Reso", id));
    }

    private ShopOrder order(ShopReturn item) {
        return orders.findById(item.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", item.getOrderId()));
    }

    private ShopReturnResponse toResponse(ShopReturn item) {
        return toResponse(item, order(item));
    }

    private ShopReturnResponse toResponse(ShopReturn item, ShopOrder order) {
        return new ShopReturnResponse(
                item.getId(),
                item.getNumber(),
                order.getId(),
                order.getNumber(),
                item.getStatus(),
                item.getReason(),
                item.getCustomerNote(),
                item.getCompanyNote(),
                item.getRequestedAt(),
                item.getDecidedAt(),
                item.getReceivedAt(),
                item.getRefundedAt(),
                item.getLines().stream()
                        .map(line -> {
                            OrderLine bought = order.getLines().get(line.getOrderLine());
                            return new ShopReturnResponse.ShopReturnLine(
                                    line.getOrderLine(),
                                    bought.getTitle(),
                                    bought.getLabel(),
                                    line.getQuantity(),
                                    line.getRestockQuantity());
                        })
                        .toList(),
                suggestedRefund(item, order),
                order.getCurrency());
    }
}
