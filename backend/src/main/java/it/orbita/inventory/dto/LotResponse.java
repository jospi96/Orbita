package it.orbita.inventory.dto;

import java.time.LocalDate;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Lotto con merce in un magazzino. */
public record LotResponse(
        UUID id,
        UUID variantId,
        String variantCode,
        String title,
        UUID warehouseId,
        String warehouseName,
        String lotCode,
        @Nullable LocalDate expiresOn,
        int quantity) {}
