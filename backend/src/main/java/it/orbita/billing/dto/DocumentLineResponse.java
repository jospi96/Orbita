package it.orbita.billing.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/** Riga in euro, senza IVA. */
public record DocumentLineResponse(
        @Nullable String code,
        String description,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal total,
        BigDecimal rate) {}
