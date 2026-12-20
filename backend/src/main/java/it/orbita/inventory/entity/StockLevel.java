package it.orbita.inventory.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/** Pezzi fisicamente presenti di una variante in un magazzino. Puo' essere negativa con la vendita sotto zero. */
@Entity
@Table(name = "inventory_stock")
public class StockLevel extends TenantScopedEntity {

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "on_hand", nullable = false)
    private int onHand;

    protected StockLevel() {}

    public StockLevel(UUID warehouseId, UUID variantId) {
        this.warehouseId = warehouseId;
        this.variantId = variantId;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public int getOnHand() {
        return onHand;
    }

    public void add(int delta) {
        this.onHand = Math.addExact(onHand, delta);
    }
}
