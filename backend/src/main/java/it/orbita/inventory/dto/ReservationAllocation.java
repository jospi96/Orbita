package it.orbita.inventory.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Da quale magazzino parte una parte della merce; senza magazzino la variante e' illimitata. */
public record ReservationAllocation(
        UUID variantId, @Nullable UUID warehouseId, int quantity) {}
