package it.orbita.inventory.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Dati di magazzino di una variante: soglia di riordino e costo medio ponderato. */
@Entity
@Table(name = "inventory_item")
public class InventoryItem extends TenantScopedEntity {

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "reorder_threshold")
    private @Nullable Integer reorderThreshold;

    @Column(name = "average_cost", precision = 12, scale = 4)
    private @Nullable BigDecimal averageCost;

    protected InventoryItem() {}

    public InventoryItem(UUID variantId) {
        this.variantId = variantId;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public @Nullable Integer getReorderThreshold() {
        return reorderThreshold;
    }

    public @Nullable BigDecimal getAverageCost() {
        return averageCost;
    }

    public void changeThreshold(@Nullable Integer threshold) {
        if (threshold != null && threshold < 0) {
            throw new DomainValidationException("La soglia di riordino non puo' essere negativa");
        }
        this.reorderThreshold = threshold;
    }

    /**
     * Aggiorna il costo medio ponderato con un carico.
     *
     * @param stockBefore pezzi in giacenza prima del carico, in tutti i magazzini
     */
    public void receive(int stockBefore, int quantity, BigDecimal unitCost) {
        if (averageCost == null || stockBefore <= 0) {
            averageCost = unitCost.setScale(4, RoundingMode.HALF_UP);
            return;
        }
        BigDecimal total = averageCost
                .multiply(BigDecimal.valueOf(stockBefore))
                .add(unitCost.multiply(BigDecimal.valueOf(quantity)));
        averageCost = total.divide(BigDecimal.valueOf((long) stockBefore + quantity), 4, RoundingMode.HALF_UP);
    }
}
