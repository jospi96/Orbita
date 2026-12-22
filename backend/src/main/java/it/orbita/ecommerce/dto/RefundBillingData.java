package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Rimborso diviso per aliquota, nella valuta dell'ordine. */
public record RefundBillingData(
        UUID refundId,
        UUID orderId,
        BigDecimal amount,
        @Nullable String reason,
        Instant refundedAt,
        List<OrderVatDto> vat) {}
