package it.orbita.billing.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/** Imponibile e imposta per aliquota; {@code foreignVat} = IVA di un altro paese UE (OSS). */
public record VatSummaryResponse(
        BigDecimal rate,
        boolean foreignVat,
        @Nullable String nature,
        @Nullable String note,
        BigDecimal taxable,
        BigDecimal vat) {}
