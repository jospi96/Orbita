package it.orbita.inventory.dto;

import java.util.List;

/**
 * Report di riordino, ordinato per fornitore; le righe senza fornitore stanno in fondo.
 *
 * @param specialOrders articoli fuori magazzino gia' venduti, da ordinare apposta
 */
public record ReorderResponse(
        int periodDays, int safetyDays, List<ReorderRow> rows, List<SpecialOrderResponse> specialOrders) {}
