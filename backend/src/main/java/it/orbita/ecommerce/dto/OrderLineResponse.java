package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record OrderLineResponse(
        UUID variantId,
        String productCode,
        String variantCode,
        String title,
        @Nullable String label,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        BigDecimal vatRate) {}
