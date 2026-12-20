package it.orbita.inventory.entity;

import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/**
 * Quantita' prenotata di una variante in un magazzino. Senza magazzino la variante non segue la
 * giacenza (prodotto virtuale illimitato) e la riga non blocca nulla.
 */
@Embeddable
public class ReservationLine {

    @Column(name = "variant_id", nullable = false)
    private UUID variantId;

    @Column(name = "warehouse_id")
    private @Nullable UUID warehouseId;

    @Column(nullable = false)
    private int quantity;

    protected ReservationLine() {}

    public ReservationLine(UUID variantId, @Nullable UUID warehouseId, int quantity) {
        this.variantId = variantId;
        this.warehouseId = warehouseId;
        this.quantity = quantity;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public @Nullable UUID getWarehouseId() {
        return warehouseId;
    }

    public int getQuantity() {
        return quantity;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ReservationLine line
                && quantity == line.quantity
                && variantId.equals(line.variantId)
                && Objects.equals(warehouseId, line.warehouseId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(variantId, warehouseId, quantity);
    }
}
