package it.orbita.inventory.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/** Come un fornitore vende una variante: suo codice, prezzo d'acquisto e giorni di consegna. */
@Entity
@Table(name = "inventory_supplier_item")
public class SupplierItem extends TenantScopedEntity {

    @Column(name = "supplier_id", nullable = false, updatable = false)
    private UUID supplierId;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "supplier_code", length = 64)
    private @Nullable String supplierCode;

    @Column(name = "purchase_price", precision = 12, scale = 4)
    private @Nullable BigDecimal purchasePrice;

    @Column(name = "lead_time_days", nullable = false)
    private int leadTimeDays;

    /** Fornitore abituale: quello proposto dal report di riordino. */
    @Column(nullable = false)
    private boolean preferred;

    protected SupplierItem() {}

    public SupplierItem(UUID supplierId, UUID variantId) {
        this.supplierId = supplierId;
        this.variantId = variantId;
    }

    public UUID getSupplierId() {
        return supplierId;
    }

    public UUID getVariantId() {
        return variantId;
    }

    public @Nullable String getSupplierCode() {
        return supplierCode;
    }

    public @Nullable BigDecimal getPurchasePrice() {
        return purchasePrice;
    }

    public int getLeadTimeDays() {
        return leadTimeDays;
    }

    public boolean isPreferred() {
        return preferred;
    }

    public void update(
            @Nullable String supplierCode, @Nullable BigDecimal purchasePrice, int leadTimeDays, boolean preferred) {
        if (leadTimeDays < 0) {
            throw new DomainValidationException("I giorni di consegna non possono essere negativi");
        }
        this.supplierCode = Strings.trimToNull(supplierCode);
        this.purchasePrice = purchasePrice;
        this.leadTimeDays = leadTimeDays;
        this.preferred = preferred;
    }

    public void unsetPreferred() {
        this.preferred = false;
    }
}
