package it.orbita.marketplace.channel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import tools.jackson.databind.JsonNode;

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.MarketplaceOrder;

/** Traduce gli ordini della Fulfillment API di eBay. */
final class EbayOrders {

    private static final Set<String> PAID = Set.of("PAID", "PARTIALLY_REFUNDED", "FULLY_REFUNDED");
    private static final String VALUE = "value";

    private EbayOrders() {}

    static MarketplaceOrder read(JsonNode order) {
        JsonNode prices = order.path("pricingSummary");
        Instant orderedAt = Objects.requireNonNull(OrderJson.instant(order.path("creationDate")));
        JsonNode shipTo = order.path("fulfillmentStartInstructions")
                .path(0)
                .path("shippingStep")
                .path("shipTo");
        String recipient = OrderJson.text(shipTo.path("fullName"));
        String buyerName = OrderJson.text(
                order.path("buyer").path("buyerRegistrationAddress").path("fullName"));
        return new MarketplaceOrder(
                order.path("orderId").asString(),
                orderedAt,
                paidAt(order, orderedAt),
                "CANCELED".equals(order.path("cancelStatus").path("cancelState").asString("")),
                true,
                OrderJson.text(prices.path("total").path("currency")),
                buyer(order.path("buyer"), shipTo, OrderJson.firstOf(recipient, buyerName)),
                note(OrderJson.text(order.path("buyerCheckoutNotes")), recipient, buyerName),
                address(shipTo.path("contactAddress"), order.path("buyer").path("taxAddress")),
                lines(order.path("lineItems")),
                OrderJson.amountOrZero(prices.path("deliveryCost").path(VALUE))
                        .add(OrderJson.amountOrZero(
                                prices.path("deliveryDiscount").path(VALUE))),
                OrderJson.amount(prices.path("total").path(VALUE)),
                refunded(order),
                parcel(order));
    }

    private static @Nullable Instant paidAt(JsonNode order, Instant orderedAt) {
        if (!PAID.contains(order.path("orderPaymentStatus").asString(""))) {
            return null;
        }
        Instant paid = OrderJson.instant(
                order.path("paymentSummary").path("payments").path(0).path("paymentDate"));
        return paid == null ? orderedAt : paid;
    }

    private static MarketplaceOrder.Buyer buyer(JsonNode buyer, JsonNode shipTo, @Nullable String name) {
        JsonNode registered = buyer.path("buyerRegistrationAddress");
        JsonNode tax = buyer.path("taxIdentifier");
        String id = OrderJson.text(tax.path("taxpayerId"));
        String type = tax.path("taxIdentifierType").asString("");
        return new MarketplaceOrder.Buyer(
                name,
                OrderJson.firstOf(OrderJson.text(registered.path("email")), OrderJson.text(shipTo.path("email"))),
                OrderJson.text(shipTo.path("primaryPhone").path("phoneNumber")),
                OrderJson.firstOf(
                        OrderJson.text(registered.path("companyName")), OrderJson.text(shipTo.path("companyName"))),
                "CODICE_FISCALE".equals(type) ? id : null,
                "VATIN".equals(type) ? id : null);
    }

    /** La merce va al destinatario: se ha comprato un'altra persona lo si annota. */
    static @Nullable String note(@Nullable String message, @Nullable String recipient, @Nullable String buyer) {
        if (recipient == null || buyer == null || recipient.equalsIgnoreCase(buyer)) {
            return message;
        }
        String bought = "Acquistato da " + buyer;
        return message == null ? bought : message + "\n" + bought;
    }

    private static @Nullable AddressDto address(JsonNode delivery, JsonNode taxAddress) {
        AddressDto address = OrderJson.address(
                delivery.path("city"),
                delivery.path("postalCode"),
                delivery.path("stateOrProvince"),
                delivery.path("countryCode"),
                delivery.path("addressLine1"),
                delivery.path("addressLine2"));
        return address != null
                ? address
                : OrderJson.address(
                        taxAddress.path("city"),
                        taxAddress.path("postalCode"),
                        taxAddress.path("stateOrProvince"),
                        taxAddress.path("countryCode"));
    }

    private static List<MarketplaceOrder.Line> lines(JsonNode items) {
        List<MarketplaceOrder.Line> lines = new ArrayList<>();
        for (JsonNode item : items) {
            int quantity = Math.max(1, item.path("quantity").asInt(1));
            // lineItemCost e' il prezzo di tutti i pezzi, prima degli sconti.
            BigDecimal cost = OrderJson.amount(item.path("lineItemCost").path(VALUE));
            lines.add(new MarketplaceOrder.Line(
                    item.path("sku").asString(""),
                    item.path("title").asString(""),
                    quantity,
                    OrderJson.unitPrice(cost, quantity)));
        }
        return lines;
    }

    private static BigDecimal refunded(JsonNode order) {
        BigDecimal refunded = BigDecimal.ZERO;
        for (JsonNode refund : order.path("paymentSummary").path("refunds")) {
            if ("REFUNDED".equals(refund.path("refundStatus").asString("REFUNDED"))) {
                refunded = refunded.add(
                        OrderJson.amountOrZero(refund.path("amount").path(VALUE)));
            }
        }
        return refunded;
    }

    private static MarketplaceOrder.@Nullable Parcel parcel(JsonNode order) {
        Instant changed = OrderJson.instant(order.path("lastModifiedDate"));
        return changed != null
                        && "FULFILLED"
                                .equals(order.path("orderFulfillmentStatus").asString(""))
                ? new MarketplaceOrder.Parcel(changed, null, null)
                : null;
    }
}
