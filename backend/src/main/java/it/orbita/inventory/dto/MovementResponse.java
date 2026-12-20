package it.orbita.inventory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.MovementType;

/** Movimento con i nomi di magazzino e variante gia' risolti per l'elenco. */
public record MovementResponse(
        UUID id,
        Instant createdAt,
        @Nullable String createdBy,
        MovementType type,
        UUID warehouseId,
        String warehouseName,
        UUID variantId,
        String variantCode,
        String title,
        int quantity,
        @Nullable BigDecimal unitCost,
        @Nullable String reference,
        @Nullable String note) {}
