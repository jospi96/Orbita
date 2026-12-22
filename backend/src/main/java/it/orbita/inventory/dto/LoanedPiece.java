package it.orbita.inventory.dto;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/** Pezzo in uso a una persona; senza magazzino se la giacenza dell'articolo non e' seguita. */
public record LoanedPiece(
        UUID variantId,
        @Nullable UUID warehouseId,
        @Nullable String serial,
        String reference) {}
