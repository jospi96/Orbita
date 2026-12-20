package it.orbita.inventory.dto;

import java.util.List;

/** Report di riordino, ordinato per fornitore; le righe senza fornitore stanno in fondo. */
public record ReorderResponse(int periodDays, int safetyDays, List<ReorderRow> rows) {}
