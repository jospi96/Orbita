package it.orbita.marketplace.channel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import tools.jackson.databind.JsonNode;

import it.orbita.ecommerce.dto.MarketplaceOrder;
import it.orbita.shared.util.TaxIds;

/** Traduce gli ordini della Orders API di Amazon, versione 2026-01-01. */
final class AmazonOrders {

    /** Pagamento non ancora autorizzato: importi e cliente arrivano dopo. */
    private static final Set<String> WAITING = Set.of("PENDING", "PENDING_AVAILABILITY");

    private static final String TAX = "TAX";
    private static final String SHIPPING = "SHIPPING";
    private static final String DISCOUNT = "DISCOUNT";

    private AmazonOrders() {}

    /** Quanto si incassa per una riga, IVA compresa. */
    private record Proceeds(
            BigDecimal total, BigDecimal shipping, @Nullable String currency) {}

    /** Vuoto se non resta nessun articolo, es. un ordine svuotato dal cliente. */
    static Optional<MarketplaceOrder> read(JsonNode order) {
        JsonNode fulfillment = order.path("fulfillment");
        String status = fulfillment.path("fulfillmentStatus").asString("");
        boolean cancelled = "CANCELLED".equals(status);
        List<MarketplaceOrder.Line> lines = new ArrayList<>();
        BigDecimal shipping = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        String currency = null;
        for (JsonNode item : order.path("orderItems")) {
            int quantity = item.path("quantityOrdered").asInt();
            if (quantity <= 0) {
                continue;
            }
            Proceeds proceeds = proceeds(item.path("proceeds"));
            if (proceeds != null) {
                shipping = shipping.add(proceeds.shipping());
                total = total.add(proceeds.total());
                currency = proceeds.currency();
            }
            lines.add(new MarketplaceOrder.Line(
                    item.path("product").path("sellerSku").asString(""),
                    item.path("product").path("title").asString(""),
                    quantity,
                    proceeds == null
                            ? null
                            : OrderJson.unitPrice(proceeds.total().subtract(proceeds.shipping()), quantity)));
        }
        if (lines.isEmpty() && !cancelled) {
            return Optional.empty();
        }
        Instant orderedAt = Objects.requireNonNull(OrderJson.instant(order.path("createdTime")));
        JsonNode delivery = order.path("recipient").path("deliveryAddress");
        String recipient = OrderJson.text(delivery.path("name"));
        String buyerName = OrderJson.text(order.path("buyer").path("buyerName"));
        return Optional.of(new MarketplaceOrder(
                order.path("orderId").asString(),
                orderedAt,
                cancelled || WAITING.contains(status) ? null : orderedAt,
                cancelled,
                !"AMAZON".equals(fulfillment.path("fulfilledBy").asString("")),
                currency,
                buyer(order, delivery, OrderJson.firstOf(recipient, buyerName)),
                EbayOrders.note(null, recipient, buyerName),
                OrderJson.address(
                        delivery.path("city"),
                        delivery.path("postalCode"),
                        delivery.path("stateOrRegion"),
                        delivery.path("countryCode"),
                        delivery.path("addressLine1"),
                        delivery.path("addressLine2"),
                        delivery.path("addressLine3")),
                lines,
                shipping,
                lines.stream().allMatch(line -> line.unitPrice() != null) ? total : null,
                BigDecimal.ZERO,
                "SHIPPED".equals(status) ? parcel(order) : null));
    }

    /**
     * Amazon elenca le imposte a parte e non dice se i prezzi le comprendono: lo si capisce dal totale. Nullo
     * se gli importi non ci sono.
     */
    private static @Nullable Proceeds proceeds(JsonNode proceeds) {
        BigDecimal total = OrderJson.amount(proceeds.path("proceedsTotal").path("amount"));
        if (total == null) {
            return null;
        }
        BigDecimal withoutTax = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal shipping = BigDecimal.ZERO;
        BigDecimal shippingTax = BigDecimal.ZERO;
        for (JsonNode part : proceeds.path("breakdowns")) {
            BigDecimal amount = OrderJson.amountOrZero(part.path("subtotal").path("amount"));
            switch (part.path("type").asString("")) {
                case TAX -> {
                    tax = tax.add(amount);
                    shippingTax = shippingTax.add(onShipping(part));
                }
                case DISCOUNT -> {
                    withoutTax = withoutTax.subtract(amount.abs());
                    shipping = shipping.subtract(onShipping(part).abs());
                }
                case SHIPPING -> {
                    withoutTax = withoutTax.add(amount);
                    shipping = shipping.add(amount);
                }
                default -> withoutTax = withoutTax.add(amount);
            }
        }
        boolean taxApart = total.subtract(withoutTax.add(tax))
                        .abs()
                        .compareTo(total.subtract(withoutTax).abs())
                < 0;
        BigDecimal grossShipping = taxApart ? shipping.add(shippingTax) : shipping;
        return new Proceeds(
                total,
                grossShipping.max(BigDecimal.ZERO).min(total),
                OrderJson.text(proceeds.path("proceedsTotal").path("currencyCode")));
    }

    private static BigDecimal onShipping(JsonNode part) {
        BigDecimal sum = BigDecimal.ZERO;
        for (JsonNode detail : part.path("detailedBreakdowns")) {
            if (SHIPPING.equals(detail.path("subtype").asString(""))) {
                sum = sum.add(OrderJson.amountOrZero(detail.path("value").path("amount")));
            }
        }
        return sum;
    }

    private static MarketplaceOrder.Buyer buyer(JsonNode order, JsonNode delivery, @Nullable String name) {
        JsonNode buyer = order.path("buyer");
        String company = OrderJson.firstOf(
                OrderJson.text(buyer.path("buyerCompanyName")), OrderJson.text(delivery.path("companyName")));
        String taxCode = null;
        String vatId = null;
        for (JsonNode registration : order.path("tax").path("taxRegistrations")) {
            String id = OrderJson.text(registration.path("taxRegistrationNumber"));
            if (id != null && "BUYER".equals(registration.path("entityType").asString(""))) {
                company = OrderJson.firstOf(OrderJson.text(registration.path("legalName")), company);
                String normal = TaxIds.normalize(id);
                if (TaxIds.isTaxCode(normal) && !TaxIds.isVatId(normal)) {
                    taxCode = normal;
                } else {
                    vatId = normal;
                }
            }
        }
        return new MarketplaceOrder.Buyer(
                name,
                OrderJson.text(buyer.path("buyerEmail")),
                OrderJson.text(delivery.path("phone")),
                company,
                taxCode,
                vatId);
    }

    /** I pacchi possono essere piu' di uno: basta il primo, l'ordine e' tutto partito. */
    private static MarketplaceOrder.@Nullable Parcel parcel(JsonNode order) {
        JsonNode sent = order.path("packages").path(0);
        Instant shippedAt = OrderJson.instant(sent.path("shipTime"));
        Instant at = shippedAt == null ? OrderJson.instant(order.path("lastUpdatedTime")) : shippedAt;
        return at == null
                ? null
                : new MarketplaceOrder.Parcel(
                        at, OrderJson.text(sent.path("carrier")), OrderJson.text(sent.path("trackingNumber")));
    }
}
