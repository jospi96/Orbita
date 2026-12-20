package it.orbita.inventory.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/** Ordine al fornitore; le righe sostituiscono quelle esistenti finche' l'ordine e' in bozza. */
public record PurchaseOrderRequest(
        @NotNull UUID supplierId,
        @NotNull UUID warehouseId,
        @Nullable LocalDate expectedOn,
        @Size(max = 1000) @Nullable String note,
        @NotEmpty @Size(max = 500) List<@Valid PurchaseOrderLineRequest> lines) {}
