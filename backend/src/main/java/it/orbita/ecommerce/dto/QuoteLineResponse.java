package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Riga di preventivo per l'operatore; {@code unitPrice} e' il prezzo tolto lo sconto. */
public record QuoteLineResponse(
        @Nullable UUID variantId,
        String code,
        String title,
        @Nullable String label,
        int quantity,
        BigDecimal listPrice,
        BigDecimal discountPercent,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        BigDecimal shipping,
        BigDecimal vatRate,
        boolean physical,
        boolean toOrder,
        @Nullable BigDecimal unitCost) {}
