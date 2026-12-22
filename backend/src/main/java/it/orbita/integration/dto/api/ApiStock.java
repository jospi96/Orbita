package it.orbita.integration.dto.api;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Giacenza di una variante.
 *
 * @param availableOnline pezzi vendibili adesso, tolti quelli prenotati; nullo se illimitati
 */
public record ApiStock(
        UUID variantId,
        String variantCode,
        String productCode,
        boolean tracked,
        int onHand,
        int reserved,
        @Nullable Integer availableOnline,
        List<Warehouse> warehouses) {

    public record Warehouse(UUID warehouseId, int onHand, int reserved) {}
}
