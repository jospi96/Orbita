package it.orbita.inventory.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.MovementType;
import it.orbita.shared.entity.TenantScopedEntity;

/** Movimento di magazzino, mai modificato dopo la registrazione: lo storico e' la fonte della verita'. */
@Entity
@Table(name = "inventory_movement")
public class StockMovement extends TenantScopedEntity {

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private MovementType type;

    /** Variazione della giacenza: positiva se la merce entra, negativa se esce. */
    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "unit_cost", precision = 12, scale = 4, updatable = false)
    private @Nullable BigDecimal unitCost;

    /** Riferimento esterno, es. l'ordine o il trasferimento che ha generato il movimento. */
    @Column(length = 100, updatable = false)
    private @Nullable String reference;

    @Column(length = 500, updatable = false)
    private @Nullable String note;

    protected StockMovement() {}

    public StockMovement(
            UUID warehouseId,
            UUID variantId,
            MovementType type,
            int quantity,
            @Nullable BigDecimal unitCost,
            @Nullable String reference,
            @Nullable String note) {
        this.warehouseId = warehouseId;
        this.variantId = variantId;
        this.type = type;
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.reference = reference;
        this.note = note;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public MovementType getType() {
        return type;
    }

    public int getQuantity() {
        return quantity;
    }

    public @Nullable BigDecimal getUnitCost() {
        return unitCost;
    }

    public @Nullable String getReference() {
        return reference;
    }

    public @Nullable String getNote() {
        return note;
    }
}
