package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record PurchaseOrderLineResponse(
        UUID id,
        UUID variantId,
        String variantCode,
        String title,
        String label,
        @Nullable String supplierCode,
        int quantity,
        int receivedQuantity,
        @Nullable BigDecimal unitCost,
        boolean trackLots,
        boolean trackExpiry,
        boolean trackSerials) {}
