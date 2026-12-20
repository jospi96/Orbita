package it.orbita.inventory.dto;

import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Sposta merce da un magazzino a un altro: registra un'uscita e un'entrata collegate. */
public record TransferRequest(
        @NotNull UUID fromWarehouseId,
        @NotNull UUID toWarehouseId,
        @NotNull UUID variantId,
        @Min(1) int quantity,
        @Size(max = 500) @Nullable String note) {}
