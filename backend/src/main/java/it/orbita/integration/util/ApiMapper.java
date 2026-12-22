package it.orbita.integration.util;

import it.orbita.ecommerce.dto.OrderLineResponse;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.dto.OrderSummaryResponse;
import it.orbita.integration.dto.api.ApiOrder;
import it.orbita.integration.dto.api.ApiOrderSummary;
import it.orbita.integration.dto.api.ApiProduct;
import it.orbita.integration.dto.api.ApiProductSummary;
import it.orbita.integration.dto.api.ApiStock;
import it.orbita.inventory.dto.StockRowResponse;
import it.orbita.product.dto.AttributeValueResponse;
import it.orbita.product.dto.ProductResponse;
import it.orbita.product.dto.ProductSummaryResponse;
import it.orbita.product.dto.VariantResponse;

/**
 * Traduce i dati di Orbita nel contratto dell'API pubblica: cambiare un DTO interno non deve cambiare
 * quello che ricevono i programmi delle aziende.
 */
public final class ApiMapper {

    private ApiMapper() {}

    public static ApiProduct product(ProductResponse product) {
        return new ApiProduct(
                product.id(),
                product.code(),
                product.type(),
                product.status(),
                product.brandName(),
                product.vatRate(),
                product.translations().stream()
                        .map(t -> new ApiProduct.Text(t.language(), t.title(), t.description()))
                        .toList(),
                product.variants().stream().map(ApiMapper::variant).toList());
    }

    public static ApiProduct.Variant variant(VariantResponse variant) {
        return new ApiProduct.Variant(
                variant.id(),
                variant.code(),
                variant.barcode(),
                variant.price(),
                variant.active(),
                variant.weightGrams(),
                variant.values().stream().map(AttributeValueResponse::value).toList());
    }

    public static ApiProductSummary summary(ProductSummaryResponse product) {
        return new ApiProductSummary(
                product.id(),
                product.code(),
                product.title(),
                product.type(),
                product.status(),
                product.brandName(),
                product.minPrice(),
                product.maxPrice());
    }

    public static ApiStock stock(StockRowResponse row) {
        return new ApiStock(
                row.variantId(),
                row.variantCode(),
                row.productCode(),
                row.trackStock(),
                row.onHand(),
                row.reserved(),
                row.availableOnline(),
                row.warehouses().stream()
                        .map(w -> new ApiStock.Warehouse(w.warehouseId(), w.onHand(), w.reserved()))
                        .toList());
    }

    public static ApiOrderSummary summary(OrderSummaryResponse order) {
        return new ApiOrderSummary(
                order.id(),
                order.number(),
                order.status(),
                order.placedAt(),
                order.customerName(),
                order.email(),
                order.total(),
                order.currency(),
                order.paid(),
                order.marketplace() == null ? null : order.marketplace().code());
    }

    public static ApiOrder order(OrderResponse order) {
        return new ApiOrder(
                order.id(),
                order.number(),
                order.status(),
                order.currency(),
                new ApiOrder.Customer(order.email(), order.firstName(), order.lastName(), order.phone()),
                new ApiOrder.Delivery(
                        order.deliveryMethod(),
                        order.shippingAddress(),
                        order.shippingRateName(),
                        order.pickupPointName(),
                        order.parcels().stream()
                                .map(p -> new ApiOrder.Parcel(
                                        p.carrier(), p.trackingNumber(), p.trackingUrl(), p.shippedAt()))
                                .toList()),
                new ApiOrder.Payment(order.paymentMethod(), order.paymentMethodName(), order.paidAt()),
                order.lines().stream().map(ApiMapper::line).toList(),
                new ApiOrder.Totals(
                        order.subtotal(),
                        order.discountTotal(),
                        order.shipping(),
                        order.paymentFee(),
                        order.total(),
                        order.vatTotal(),
                        order.refundedTotal()),
                new ApiOrder.Dates(order.placedAt(), order.shippedAt(), order.deliveredAt(), order.cancelledAt()),
                order.note(),
                order.marketplace() == null
                        ? null
                        : new ApiOrder.Marketplace(
                                order.marketplace().code(),
                                order.marketplace().name(),
                                order.marketplace().orderId()));
    }

    private static ApiOrder.Line line(OrderLineResponse line) {
        return new ApiOrder.Line(
                line.variantId(),
                line.productCode(),
                line.variantCode(),
                line.title(),
                line.label(),
                line.quantity(),
                line.unitPrice(),
                line.lineTotal(),
                line.vatRate());
    }
}
