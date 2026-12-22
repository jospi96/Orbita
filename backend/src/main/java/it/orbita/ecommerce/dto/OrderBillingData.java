package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Tutto quello che serve per fare la fattura di un ordine. Importi nella valuta dell'ordine;
 * {@code totalEur} da' il cambio applicato.
 *
 * @param accessories spedizione e supplementi di pagamento
 * @param invoice dati di fatturazione, nulli se il cliente non ha chiesto la fattura
 */
public record OrderBillingData(
        UUID orderId,
        String number,
        UUID storefrontId,
        Instant placedAt,
        @Nullable Instant paidAt,
        String currency,
        BigDecimal total,
        BigDecimal totalEur,
        BigDecimal accessories,
        String paymentMethod,
        String email,
        String firstName,
        String lastName,
        @Nullable AddressDto shippingAddress,
        @Nullable InvoiceResponse invoice,
        List<OrderLineResponse> lines,
        List<OrderVatDto> vat) {}
