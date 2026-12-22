package it.orbita.ecommerce.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/** Riga di preventivo come la vede il cliente. */
public record PublicQuoteLine(
        @Nullable String code,
        String title,
        @Nullable String label,
        int quantity,
        BigDecimal listPrice,
        BigDecimal discountPercent,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        BigDecimal shipping) {}
