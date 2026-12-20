package it.orbita.inventory.dto;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ReservationLineRequest(
        @NotNull UUID variantId, @Min(1) int quantity) {}
