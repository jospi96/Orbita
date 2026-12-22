package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.OrderRefundRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.ShopReturnRepository;
import it.orbita.ecommerce.dto.RefundRequest;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.OrderRefund;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.ShopReturn;
import it.orbita.ecommerce.event.OrderRefunded;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.payment.PaymentMethod;
import it.orbita.ecommerce.payment.PaymentRefund;
import it.orbita.ecommerce.service.OrderRefundService;
import it.orbita.extension.service.ExtensionService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Rimborso di un ordine, con il provider del pagamento o a mano. */
@Service
@Transactional
class OrderRefundServiceImpl implements OrderRefundService {

    private final ShopOrderRepository orders;
    private final OrderRefundRepository refunds;
    private final ShopReturnRepository returns;
    private final ExtensionService extensions;
    private final Map<String, PaymentMethod> methods;
    private final ShopMessageServiceImpl messages;
    private final ApplicationEventPublisher events;
    private final ActivityLog activities;
    private final Clock clock;

    OrderRefundServiceImpl(
            ShopOrderRepository orders,
            OrderRefundRepository refunds,
            ShopReturnRepository returns,
            ExtensionService extensions,
            List<PaymentMethod> methods,
            ShopMessageServiceImpl messages,
            ApplicationEventPublisher events,
            ActivityLog activities,
            Clock clock) {
        this.orders = orders;
        this.refunds = refunds;
        this.returns = returns;
        this.extensions = extensions;
        this.methods = methods.stream().collect(Collectors.toMap(PaymentMethod::code, Function.identity()));
        this.messages = messages;
        this.events = events;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public void refund(UUID orderId, RefundRequest request) {
        refund(lock(orderId), request.amount(), request.reason(), null);
        messages(orderId, request.amount());
    }

    /** L'ordine bloccato: due rimborsi insieme non devono superare l'incassato. */
    ShopOrder lock(UUID orderId) {
        return orders.lockById(orderId).orElseThrow(() -> new ResourceNotFoundException("Ordine", orderId));
    }

    void messages(UUID orderId, BigDecimal amount) {
        orders.findById(orderId)
                .ifPresent(order -> messages.order(
                        order,
                        "order.refunded",
                        ShopMessageServiceImpl.text(
                                order, "order.refunded.amount", ShopMessageServiceImpl.amount(order, amount))));
    }

    /**
     * Registra il rimborso e poi chiama il provider: se rifiuta, l'eccezione annulla tutto. La chiave
     * dipende da quanto era gia' stato reso, cosi' un nuovo tentativo dopo un errore non paga due volte.
     */
    void refund(ShopOrder order, BigDecimal amount, @Nullable String reason, @Nullable UUID returnId) {
        Instant now = clock.instant();
        String key = "orbita-refund-" + order.getToken() + "-"
                + order.getRefundedTotal().movePointRight(2).toBigInteger() + "-"
                + amount.movePointRight(2).toBigInteger();
        order.refund(amount, now);
        OrderRefund refund = new OrderRefund(order.getId(), returnId, amount, reason, now);
        refund.splitVat(OrderVatServiceImpl.splitRefund(
                order,
                amount,
                returnedParts(order, returnId),
                refunds.findByOrderIdOrderByRefundedAtAsc(order.getId()).stream()
                        .flatMap(previous -> previous.getVat().stream())
                        .toList()));
        refunds.saveAndFlush(refund);
        PaymentMethod method = methods.get(order.getPaymentMethod());
        if (isAutomatic(order) && method != null && order.getPaymentReference() != null) {
            Map<String, String> config = extensions
                    .configuration(method.code())
                    .orElseThrow(() -> new BusinessRuleException(
                            EcommerceErrorCode.REFUND_NOT_ALLOWED,
                            "Per rimborsare riattiva l'estensione " + method.displayName()));
            String reference = method.refund(
                    new PaymentRefund(order.getPaymentReference(), amount, order.getCurrency(), key), config);
            refund.madeBy(method.displayName(), reference);
        }
        activities.record(
                "ORDER_REFUNDED",
                "Ordine " + order.getNumber() + ": rimborsati " + amount.toPlainString() + " " + order.getCurrency());
        events.publishEvent(
                new OrderRefunded(order.getTenantId(), order.getId(), order.getNumber(), refund.getId(), amount));
    }

    /** Articoli del reso con la loro aliquota; vuoto per un rimborso libero. */
    private List<OrderVatServiceImpl.Part> returnedParts(ShopOrder order, @Nullable UUID returnId) {
        if (returnId == null) {
            return List.of();
        }
        List<OrderLine> lines = order.getLines();
        return returns.findById(returnId).map(ShopReturn::getLines).orElse(List.of()).stream()
                .map(returned -> {
                    OrderLine line = lines.get(returned.getOrderLine());
                    return new OrderVatServiceImpl.Part(
                            line.getVatRate(),
                            line.getUnitPrice().multiply(BigDecimal.valueOf(returned.getQuantity())));
                })
                .toList();
    }

    /** Vero se i soldi tornano da soli attraverso il provider del pagamento. */
    boolean isAutomatic(ShopOrder order) {
        PaymentMethod method = methods.get(order.getPaymentMethod());
        return method != null && method.supportsRefunds() && order.getPaymentReference() != null;
    }
}
