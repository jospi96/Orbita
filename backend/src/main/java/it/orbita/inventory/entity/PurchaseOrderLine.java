package it.orbita.inventory.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;

/** Riga di un ordine al fornitore: quantita' ordinata e quantita' gia' arrivata. */
@Entity
@Table(name = "inventory_purchase_order_line")
public class PurchaseOrderLine extends TenantScopedEntity {

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "supplier_code", length = 64)
    private @Nullable String supplierCode;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "received_quantity", nullable = false)
    private int receivedQuantity;

    @Column(name = "unit_cost", precision = 12, scale = 4)
    private @Nullable BigDecimal unitCost;

    protected PurchaseOrderLine() {}

    public PurchaseOrderLine(
            UUID orderId, UUID variantId, @Nullable String supplierCode, int quantity, @Nullable BigDecimal unitCost) {
        this.orderId = orderId;
        this.variantId = variantId;
        this.supplierCode = supplierCode;
        this.unitCost = unitCost;
        changeQuantity(quantity);
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public @Nullable String getSupplierCode() {
        return supplierCode;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getReceivedQuantity() {
        return receivedQuantity;
    }

    public int getMissing() {
        return Math.max(quantity - receivedQuantity, 0);
    }

    public @Nullable BigDecimal getUnitCost() {
        return unitCost;
    }

    public void changeQuantity(int quantity) {
        if (quantity < 1) {
            throw new DomainValidationException("La quantita' ordinata deve essere almeno 1");
        }
        this.quantity = quantity;
    }

    public void change(int quantity, @Nullable BigDecimal unitCost) {
        changeQuantity(quantity);
        this.unitCost = unitCost;
    }

    public void receive(int arrived) {
        this.receivedQuantity += arrived;
    }
}
