package it.orbita.integration.dto.api;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Giacenza contata in un magazzino: sostituisce quella registrata con una rettifica. */
public record ApiStockUpdate(
        @NotNull UUID warehouseId,
        @NotNull @Min(0) @Max(10_000_000) Integer onHand,
        @Nullable @Size(max = 400) String note) {}
