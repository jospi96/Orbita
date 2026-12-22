package it.orbita.inventory.dto;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/** Articolo fuori magazzino da ordinare per una vendita; il costo di un pezzo e' in euro. */
public record SpecialOrderRequest(
        @Nullable String code,
        String description,
        int quantity,
        @Nullable BigDecimal unitCost) {}
