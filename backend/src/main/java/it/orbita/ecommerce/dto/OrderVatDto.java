package it.orbita.ecommerce.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.VatTreatment;

/** Parte di un ordine o di un rimborso con la stessa aliquota; {@code gross} comprende {@code vat}. */
public record OrderVatDto(
        BigDecimal rate,
        BigDecimal gross,
        BigDecimal vat,
        VatTreatment treatment,
        @Nullable String nature,
        @Nullable String note) {}
