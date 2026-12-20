package it.orbita.inventory.dto;

import java.math.BigDecimal;

/**
 * Riepilogo del magazzino.
 *
 * @param value valore della giacenza al costo medio ponderato (solo varianti con costo noto)
 * @param lowStock varianti alla soglia di riordino o sotto
 */
public record InventorySummaryResponse(BigDecimal value, int lowStock, int warehouses) {}
