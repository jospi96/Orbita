package it.orbita.ecommerce.dto;

import java.math.BigDecimal;

/** IVA compresa nel totale per una aliquota. */
public record VatLine(BigDecimal rate, BigDecimal amount) {}
