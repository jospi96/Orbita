package it.orbita.inventory.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import it.orbita.shared.entity.TenantScopedEntity;

/**
 * Regole di magazzino di un prodotto, valide per tutte le sue varianti. Senza riga si usano i
 * valori predefiniti: giacenza seguita per i prodotti fisici, illimitata per i virtuali, niente
 * vendita sotto zero.
 */
@Entity
@Table(name = "inventory_policy")
public class StockPolicy extends TenantScopedEntity {

    @Column(name = "product_id", nullable = false, updatable = false)
    private UUID productId;

    @Column(name = "track_stock", nullable = false)
    private boolean trackStock;

    @Column(name = "allow_backorder", nullable = false)
    private boolean allowBackorder;

    protected StockPolicy() {}

    public StockPolicy(UUID productId) {
        this.productId = productId;
    }

    public UUID getProductId() {
        return productId;
    }

    public boolean isTrackStock() {
        return trackStock;
    }

    public boolean isAllowBackorder() {
        return allowBackorder;
    }

    public void update(boolean trackStock, boolean allowBackorder) {
        this.trackStock = trackStock;
        this.allowBackorder = allowBackorder;
    }
}
