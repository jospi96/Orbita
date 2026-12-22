package it.orbita.integration.dto.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.OrderStatus;

/**
 * Ordine con importi nella sua valuta, IVA inclusa. Email e nome sono vuoti se un marketplace non li
 * comunica. Il link segreto del cliente non e' mai compreso.
 */
public record ApiOrder(
        UUID id,
        String number,
        OrderStatus status,
        String currency,
        Customer customer,
        Delivery delivery,
        Payment payment,
        List<Line> lines,
        Totals totals,
        Dates dates,
        @Nullable String note,
        @Nullable Marketplace marketplace) {

    /** Marketplace da cui arriva l'ordine, con il numero che ha li'. */
    public record Marketplace(String code, String name, String orderId) {}

    public record Customer(
            String email,
            String firstName,
            String lastName,
            @Nullable String phone) {}

    public record Delivery(
            DeliveryMethod method,
            @Nullable AddressDto address,
            @Nullable String service,
            @Nullable String pickupPoint,
            List<Parcel> parcels) {}

    public record Parcel(
            @Nullable String carrier,
            @Nullable String trackingNumber,
            @Nullable String trackingUrl,
            Instant shippedAt) {}

    public record Payment(
            String method, String name, @Nullable Instant paidAt) {}

    /** Senza variante e' un articolo fuori catalogo venduto con un preventivo. */
    public record Line(
            @Nullable UUID variantId,
            String productCode,
            String variantCode,
            String title,
            @Nullable String label,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal total,
            BigDecimal vatRate) {}

    public record Totals(
            BigDecimal subtotal,
            BigDecimal discount,
            BigDecimal shipping,
            BigDecimal paymentFee,
            BigDecimal total,
            BigDecimal vat,
            BigDecimal refunded) {}

    public record Dates(
            Instant placedAt,
            @Nullable Instant shippedAt,
            @Nullable Instant deliveredAt,
            @Nullable Instant cancelledAt) {}
}
