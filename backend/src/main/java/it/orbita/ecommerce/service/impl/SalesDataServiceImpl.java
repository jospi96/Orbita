package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToIntFunction;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.OrderRefundRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.ShopReturnRepository;
import it.orbita.ecommerce.dto.SaleData;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.OrderRefund;
import it.orbita.ecommerce.entity.OrderTotals;
import it.orbita.ecommerce.entity.ReturnLine;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.ShopReturn;
import it.orbita.ecommerce.model.ReturnStatus;
import it.orbita.ecommerce.service.SalesDataService;

@Service
@Transactional(readOnly = true)
class SalesDataServiceImpl implements SalesDataService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int BATCH = 500;
    private static final String HOME = "IT";

    private final ShopOrderRepository orders;
    private final OrderRefundRepository refunds;
    private final ShopReturnRepository returns;

    SalesDataServiceImpl(ShopOrderRepository orders, OrderRefundRepository refunds, ShopReturnRepository returns) {
        this.orders = orders;
        this.refunds = refunds;
        this.returns = returns;
    }

    @Override
    public List<SaleData> sales(Instant from, Instant to) {
        List<ShopOrder> paid = orders.paidBetween(from, to);
        Map<UUID, List<OrderRefund>> refundsOf = new HashMap<>();
        Map<UUID, List<ShopReturn>> returnsOf = new HashMap<>();
        List<UUID> ids = paid.stream().map(ShopOrder::getId).toList();
        for (int start = 0; start < ids.size(); start += BATCH) {
            List<UUID> batch = ids.subList(start, Math.min(start + BATCH, ids.size()));
            refunds.findByOrderIdInOrderByRefundedAtAsc(batch)
                    .forEach(r -> refundsOf
                            .computeIfAbsent(r.getOrderId(), k -> new ArrayList<>())
                            .add(r));
            returns.findByOrderIdInAndStatusIn(batch, EnumSet.of(ReturnStatus.RECEIVED, ReturnStatus.REFUNDED))
                    .forEach(r -> returnsOf
                            .computeIfAbsent(r.getOrderId(), k -> new ArrayList<>())
                            .add(r));
        }
        return paid.stream()
                .map(order -> new OrderSplit(
                                order,
                                refundsOf.getOrDefault(order.getId(), List.of()),
                                returnsOf.getOrDefault(order.getId(), List.of()))
                        .toSale())
                .toList();
    }

    /**
     * Divide l'incassato di un ordine tra le righe e le spese accessorie, che stanno all'ultimo posto.
     * Lo sconto pesa in proporzione sulle righe, come per l'IVA; un reso pesa sugli articoli resi e un
     * rimborso libero su tutto quello che resta.
     */
    private static final class OrderSplit {

        private final ShopOrder order;
        private final List<OrderLine> lines;
        private final List<OrderRefund> refunds;
        private final List<ShopReturn> returns;
        private final BigDecimal[] initial;
        private final BigDecimal[] left;

        OrderSplit(ShopOrder order, List<OrderRefund> refunds, List<ShopReturn> returns) {
            this.order = order;
            this.lines = order.getLines();
            this.refunds = refunds;
            this.returns = returns;
            this.initial = shares();
            this.left = initial.clone();
            refunds.forEach(this::takeRefund);
        }

        private BigDecimal[] shares() {
            OrderTotals totals = order.getTotals();
            BigDecimal subtotal = lines.stream().map(OrderLine::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal factor = BigDecimal.ONE.subtract(ratio(totals.getDiscount(), subtotal));
            BigDecimal[] shares = new BigDecimal[lines.size() + 1];
            for (int i = 0; i < lines.size(); i++) {
                shares[i] = lines.get(i).getLineTotal().multiply(factor);
            }
            shares[lines.size()] = totals.getShipping().add(totals.getPaymentFee());
            return shares;
        }

        private void takeRefund(OrderRefund refund) {
            BigDecimal rest = refund.getAmount();
            if (refund.getReturnId() != null) {
                BigDecimal[] weights = new BigDecimal[left.length];
                Arrays.fill(weights, BigDecimal.ZERO);
                returns.stream()
                        .filter(r -> refund.getReturnId().equals(r.getId()))
                        .flatMap(r -> r.getLines().stream())
                        .forEach(r -> {
                            int line = r.getOrderLine();
                            BigDecimal value = initial[line]
                                    .multiply(BigDecimal.valueOf(r.getQuantity()))
                                    .divide(
                                            BigDecimal.valueOf(lines.get(line).getQuantity()),
                                            10,
                                            RoundingMode.HALF_UP);
                            weights[line] = weights[line].add(value).min(left[line]);
                        });
                // Agli articoli resi va al massimo il loro valore; il di piu' e' un rimborso libero.
                BigDecimal onArticles = rest.min(sum(weights));
                take(onArticles, weights);
                rest = rest.subtract(onArticles);
            }
            take(rest, left.clone());
        }

        private void take(BigDecimal amount, BigDecimal[] weights) {
            BigDecimal ratio = ratio(amount, sum(weights));
            for (int i = 0; i < left.length; i++) {
                left[i] = left[i].subtract(weights[i].multiply(ratio));
            }
        }

        SaleData toSale() {
            OrderTotals totals = order.getTotals();
            BigDecimal toEuros = ratio(totals.getTotalEur(), totals.getTotal());
            List<SaleData.Line> sold = new ArrayList<>();
            BigDecimal gross = BigDecimal.ZERO;
            BigDecimal net = BigDecimal.ZERO;
            BigDecimal topRate = BigDecimal.ZERO;
            for (int i = 0; i < lines.size(); i++) {
                OrderLine line = lines.get(i);
                BigDecimal lineGross = left[i].multiply(toEuros);
                BigDecimal lineNet = withoutVat(lineGross, line.getVatRate());
                gross = gross.add(lineGross);
                net = net.add(lineNet);
                topRate = topRate.max(line.getVatRate());
                sold.add(new SaleData.Line(
                        line.getVariantId(),
                        line.getProductCode(),
                        line.getVariantCode(),
                        line.getTitle(),
                        line.getLabel(),
                        line.getQuantity() - returned(i, ReturnLine::getQuantity),
                        line.getQuantity() - returned(i, ReturnLine::getRestockQuantity),
                        lineGross,
                        lineNet,
                        line.getUnitCost()));
            }
            BigDecimal accessories = left[lines.size()].multiply(toEuros);
            BigDecimal accessoriesNet = withoutVat(accessories, topRate);
            BigDecimal refunded = refunds.stream()
                    .map(OrderRefund::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .multiply(toEuros);
            return new SaleData(
                    order.getId(),
                    order.getNumber(),
                    Objects.requireNonNull(order.getPaidAt()),
                    order.getChannel(),
                    order.getMarketplace() == null
                            ? null
                            : order.getMarketplace().getName(),
                    country(),
                    gross.add(accessories),
                    net.add(accessoriesNet),
                    accessories,
                    accessoriesNet,
                    refunded,
                    sold);
        }

        private int returned(int line, ToIntFunction<ReturnLine> pieces) {
            return returns.stream()
                    .flatMap(r -> r.getLines().stream())
                    .filter(r -> r.getOrderLine() == line)
                    .mapToInt(pieces)
                    .sum();
        }

        private String country() {
            if (order.getShippingAddress() != null) {
                return order.getShippingAddress().getCountry();
            }
            return order.getInvoice() == null
                    ? HOME
                    : order.getInvoice().getAddress().getCountry();
        }

        private static BigDecimal sum(BigDecimal[] values) {
            return Arrays.stream(values).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        private static BigDecimal ratio(BigDecimal part, BigDecimal whole) {
            return whole.signum() == 0 ? BigDecimal.ZERO : part.divide(whole, 10, RoundingMode.HALF_UP);
        }

        private static BigDecimal withoutVat(BigDecimal gross, BigDecimal rate) {
            return gross.multiply(HUNDRED).divide(HUNDRED.add(rate), 10, RoundingMode.HALF_UP);
        }
    }
}
