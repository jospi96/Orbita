package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.ReturnStatus;

/** Reso con le sue righe. {@code suggestedRefund} e' calcolato dalle righe rese, al netto degli sconti. */
public record ShopReturnResponse(
        UUID id,
        String number,
        UUID orderId,
        String orderNumber,
        ReturnStatus status,
        String reason,
        @Nullable String customerNote,
        @Nullable String companyNote,
        Instant requestedAt,
        @Nullable Instant decidedAt,
        @Nullable Instant receivedAt,
        @Nullable Instant refundedAt,
        List<ShopReturnLine> lines,
        BigDecimal suggestedRefund,
        String currency) {

    /** {@code orderLine} e' la posizione della riga nell'ordine, da zero. */
    public record ShopReturnLine(
            int orderLine, String title, @Nullable String label, int quantity, int restockQuantity) {}
}
