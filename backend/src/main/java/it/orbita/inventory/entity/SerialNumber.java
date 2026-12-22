package it.orbita.inventory.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.SerialStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Numero di serie di un pezzo, univoco per variante. */
@Entity
@Table(name = "inventory_serial")
public class SerialNumber extends TenantScopedEntity {

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(nullable = false, length = 100, updatable = false)
    private String serial;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SerialStatus status = SerialStatus.IN_STOCK;

    /** Riferimento della vendita (ordine) quando il pezzo esce. */
    @Column(length = 100)
    private @Nullable String reference;

    protected SerialNumber() {}

    public SerialNumber(UUID variantId, UUID warehouseId, String serial) {
        this.variantId = variantId;
        this.warehouseId = warehouseId;
        this.serial = Strings.requireText(serial, "Numero di serie");
    }

    public UUID getVariantId() {
        return variantId;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public String getSerial() {
        return serial;
    }

    public SerialStatus getStatus() {
        return status;
    }

    public @Nullable String getReference() {
        return reference;
    }

    public void sell(@Nullable String reference) {
        this.status = SerialStatus.SOLD;
        this.reference = reference;
    }

    /** Consegna a una persona dell'azienda. */
    public void assign(String reference) {
        this.status = SerialStatus.ASSIGNED;
        this.reference = reference;
    }

    /** Il pezzo in uso e' perso o rotto. */
    public void retire() {
        this.status = SerialStatus.RETIRED;
    }

    public void moveTo(UUID warehouseId) {
        this.warehouseId = warehouseId;
    }

    /** Rientro di un pezzo reso. */
    public void restock(UUID warehouseId) {
        this.status = SerialStatus.IN_STOCK;
        this.warehouseId = warehouseId;
        this.reference = null;
    }
}
