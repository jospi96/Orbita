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
 * {@code paymentAction} c'e' solo alla conferma di un pagamento online: i dati per pagare nel browser
 * (es. {@code provider}, {@code publishableKey} e {@code clientSecret} di Stripe, {@code redirectUrl} di PayPal).
 * {@code statusName} e' lo stato aggiunto dall'azienda, se il cliente lo puo' vedere.
 * {@code cancellableUntil} dice fino a quando il cliente puo' annullare l'ordine da solo; nullo se non puo'.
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
        @Nullable InvoiceResponse invoice,
        @Nullable String discountCode,
        BigDecimal discountTotal,
        @Nullable String statusName,
        @Nullable Instant shippedAt,
        @Nullable Instant readyAt,
        @Nullable Instant deliveredAt,
        BigDecimal refundedTotal,
        List<OrderParcelResponse> parcels,
        Map<String, String> paymentAction,
        @Nullable MarketplaceInfo marketplace,
        @Nullable Instant cancellableUntil) {}
