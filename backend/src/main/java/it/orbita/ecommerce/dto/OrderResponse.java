package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.OrderStatus;

/**
 * Ordine con importi nella sua valuta, IVA inclusa. {@code token} e' il segreto del link con cui
 * l'ospite segue l'ordine; {@code paymentInfo} contiene le istruzioni di pagamento (es. IBAN e causale).
 */
public record OrderResponse(
        UUID id,
        String number,
        String token,
        OrderStatus status,
        Instant placedAt,
        String currency,
        String email,
        String firstName,
        String lastName,
        @Nullable String phone,
        @Nullable String note,
        DeliveryMethod deliveryMethod,
        @Nullable AddressDto shippingAddress,
        @Nullable String shippingRateName,
        @Nullable String pickupPointName,
        @Nullable String pickupPointAddress,
        int shipments,
        String paymentMethod,
        String paymentMethodName,
        @Nullable Instant paymentDueAt,
        @Nullable Instant paidAt,
        @Nullable Instant cancelledAt,
        Map<String, String> paymentInfo,
        List<OrderLineResponse> lines,
        BigDecimal subtotal,
        BigDecimal shipping,
        BigDecimal paymentFee,
        BigDecimal total,
        BigDecimal vatTotal,
        @Nullable InvoiceResponse invoice) {}
