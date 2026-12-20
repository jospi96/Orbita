package it.orbita.inventory.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** Crea un ordine in bozza con le quantita' suggerite dal riordino per un fornitore. */
public record FromReorderRequest(
        @NotNull UUID supplierId, @NotNull UUID warehouseId) {}
