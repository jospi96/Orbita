package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record SupplierItemResponse(
        UUID id,
        UUID supplierId,
        String supplierName,
        UUID variantId,
        String variantCode,
        String title,
        String label,
        @Nullable String supplierCode,
        @Nullable BigDecimal purchasePrice,
        int leadTimeDays,
        boolean preferred) {}
