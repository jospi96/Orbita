package it.orbita.inventory.entity;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Pezzi di un lotto in un magazzino, con la scadenza se il prodotto la segue. */
@Entity
@Table(name = "inventory_lot")
public class StockLot extends TenantScopedEntity {

    @Column(name = "warehouse_id", nullable = false, updatable = false)
    private UUID warehouseId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "lot_code", nullable = false, length = 64, updatable = false)
    private String lotCode;

    @Column(name = "expires_on")
    private @Nullable LocalDate expiresOn;

    @Column(nullable = false)
    private int quantity;

    protected StockLot() {}

    public StockLot(UUID warehouseId, UUID variantId, String lotCode, @Nullable LocalDate expiresOn) {
        this.warehouseId = warehouseId;
        this.variantId = variantId;
        this.lotCode = Strings.requireText(lotCode, "Lotto");
        this.expiresOn = expiresOn;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public String getLotCode() {
        return lotCode;
    }

    public @Nullable LocalDate getExpiresOn() {
        return expiresOn;
    }

    /** Il giorno della scadenza si vende ancora. */
    public boolean isExpired(LocalDate today) {
        return expiresOn != null && expiresOn.isBefore(today);
    }

    public int getQuantity() {
        return quantity;
    }

    public void add(int delta) {
        this.quantity = Math.addExact(quantity, delta);
    }

    /** Una scadenza indicata dopo il primo carico completa il lotto. */
    public void expiresOn(@Nullable LocalDate date) {
        if (expiresOn == null) {
            this.expiresOn = date;
        }
    }
}
