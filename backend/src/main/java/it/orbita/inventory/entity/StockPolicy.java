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

    /** Lotti: ogni carico indica il lotto, le vendite prelevano dal lotto che scade prima. */
    @Column(name = "track_lots", nullable = false)
    private boolean trackLots;

    /** Scadenze dei lotti, per avvisare sui lotti in scadenza. Richiede i lotti. */
    @Column(name = "track_expiry", nullable = false)
    private boolean trackExpiry;

    /** Numeri di serie: ogni pezzo caricato ha il suo. */
    @Column(name = "track_serials", nullable = false)
    private boolean trackSerials;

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

    public boolean isTrackLots() {
        return trackLots;
    }

    public boolean isTrackExpiry() {
        return trackExpiry;
    }

    public boolean isTrackSerials() {
        return trackSerials;
    }

    public void update(
            boolean trackStock, boolean allowBackorder, boolean trackLots, boolean trackExpiry, boolean trackSerials) {
        this.trackStock = trackStock;
        this.allowBackorder = allowBackorder;
        // La scadenza vive sul lotto: senza lotti non si segue.
        this.trackLots = trackLots || trackExpiry;
        this.trackExpiry = trackExpiry;
        this.trackSerials = trackSerials;
    }
}
