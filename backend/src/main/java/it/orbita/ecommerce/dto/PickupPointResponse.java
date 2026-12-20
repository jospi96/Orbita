package it.orbita.ecommerce.dto;

import java.math.BigDecimal;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public record PickupPointResponse(
        UUID id,
        UUID warehouseId,
        @Nullable String warehouseName,
        String name,
        String address,
        @Nullable String openingHours,
        BigDecimal fee,
        int position,
        boolean active) {}
