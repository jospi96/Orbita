package it.orbita.ecommerce.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.OrderRefundRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.OrderBillingData;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.OrderVatDto;
import it.orbita.ecommerce.dto.RefundBillingData;
import it.orbita.ecommerce.entity.OrderRefund;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.OrderVat;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.service.OrderBillingService;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class OrderBillingServiceImpl implements OrderBillingService {

    private final ShopOrderRepository orders;
    private final OrderRefundRepository refunds;
    private final OrderViewServiceImpl views;
    private final ShopMessageServiceImpl messages;

    OrderBillingServiceImpl(
            ShopOrderRepository orders,
            OrderRefundRepository refunds,
            OrderViewServiceImpl views,
            ShopMessageServiceImpl messages) {
        this.orders = orders;
        this.refunds = refunds;
        this.views = views;
        this.messages = messages;
    }

    @Override
    public OrderBillingData order(UUID orderId) {
        return toData(find(orderId));
    }

    @Override
    public Optional<OrderBillingData> findByNumber(String number) {
        return orders.findByNumber(number.trim().toUpperCase(Locale.ROOT)).map(this::toData);
    }

    @Override
    public RefundBillingData refund(UUID refundId) {
        return refunds.findById(refundId)
                .map(this::toData)
                .orElseThrow(() -> new ResourceNotFoundException("Rimborso", refundId));
    }

    @Override
    public List<RefundBillingData> refunds(UUID orderId) {
        return refunds.findByOrderIdOrderByRefundedAtAsc(orderId).stream()
                .map(this::toData)
                .toList();
    }

    @Override
    @Transactional
    public void announceDocument(UUID orderId, boolean creditNote, String documentNumber) {
        ShopOrder order = find(orderId);
        String key = creditNote ? "order.credit-note" : "order.invoice";
        messages.order(order, key, ShopMessageServiceImpl.text(order, "order.document.number", documentNumber));
    }

    private ShopOrder find(UUID orderId) {
        return orders.findById(orderId).orElseThrow(() -> new ResourceNotFoundException("Ordine", orderId));
    }

    private OrderBillingData toData(ShopOrder order) {
        OrderResponse view = views.toResponse(order);
        OrderTotals totals = order.getTotals();
        return new OrderBillingData(
                order.getId(),
                order.getNumber(),
                order.getStorefrontId(),
                order.getPlacedAt(),
                order.getPaidAt(),
                order.getCurrency(),
                totals.getTotal(),
                totals.getTotalEur(),
                totals.getShipping().add(totals.getPaymentFee()),
                order.getPaymentMethod(),
                view.email(),
                view.firstName(),
                view.lastName(),
                view.shippingAddress(),
                view.invoice(),
                view.lines(),
                toDtos(OrderVatServiceImpl.of(order)));
    }

    private RefundBillingData toData(OrderRefund refund) {
        List<OrderVat> vat = refund.getVat();
        if (vat.isEmpty()) {
            // Rimborsi registrati prima delle regole IVA.
            vat = OrderVatServiceImpl.splitRefund(find(refund.getOrderId()), refund.getAmount(), List.of(), List.of());
        }
        return new RefundBillingData(
                refund.getId(),
                refund.getOrderId(),
                refund.getAmount(),
                refund.getReason(),
                refund.getRefundedAt(),
                toDtos(vat));
    }

    private static List<OrderVatDto> toDtos(List<OrderVat> vat) {
        return vat.stream()
                .map(share -> new OrderVatDto(
                        share.getRate(),
                        share.getGross(),
                        share.getVat(),
                        share.getTreatment(),
                        share.getNature(),
                        share.getNote()))
                .toList();
    }
}
