package it.orbita.ecommerce.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Merce da prelevare per uno o piu' ordini, divisa per magazzino.
 *
 * @param offStock articoli fuori catalogo, venduti con un preventivo: non hanno un magazzino
 */
public record PickingListResponse(List<String> orders, List<PickingWarehouse> warehouses, List<PickingLine> offStock) {

    public record PickingWarehouse(String name, List<PickingLine> lines) {}

    /** {@code serials}: i pezzi precisi da prendere, se il prodotto ha i numeri di serie. */
    public record PickingLine(
            String orderNumber,
            String productCode,
            String variantCode,
            String title,
            @Nullable String label,
            int quantity,
            List<String> serials) {}
}
