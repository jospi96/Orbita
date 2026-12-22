package it.orbita.inventory.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.model.SpecialOrderStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.util.Strings;

/** Articolo venduto che non e' in magazzino (riga libera di un preventivo): va ordinato apposta. */
@Entity
@Table(name = "inventory_special_order")
public class SpecialOrder extends TenantScopedEntity {

    /** Vendita da cui nasce, es. il numero d'ordine. */
    @Column(nullable = false, length = 100, updatable = false)
    private String reference;

    @Column(length = 64)
    private @Nullable String code;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false)
    private int quantity;

    /** Costo previsto di un pezzo, in euro. */
    @Column(name = "unit_cost", precision = 12, scale = 4)
    private @Nullable BigDecimal unitCost;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SpecialOrderStatus status = SpecialOrderStatus.OPEN;

    @Column(name = "asked_at", nullable = false, updatable = false)
    private Instant askedAt;

    @Column(name = "ordered_at")
    private @Nullable Instant orderedAt;

    protected SpecialOrder() {}

    public SpecialOrder(
            String reference,
            @Nullable String code,
            String description,
            int quantity,
            @Nullable BigDecimal unitCost,
            Instant now) {
        this.reference = reference;
        this.code = code;
        this.description = Strings.requireText(description, "Descrizione");
        this.quantity = quantity;
        this.unitCost = unitCost;
        this.askedAt = now;
    }

    public void markOrdered(Instant now) {
        this.status = SpecialOrderStatus.ORDERED;
        this.orderedAt = now;
    }

    public void reopen() {
        this.status = SpecialOrderStatus.OPEN;
        this.orderedAt = null;
    }

    public String getReference() {
        return reference;
    }

    public @Nullable String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public int getQuantity() {
        return quantity;
    }

    public @Nullable BigDecimal getUnitCost() {
        return unitCost;
    }

    public SpecialOrderStatus getStatus() {
        return status;
    }

    public Instant getAskedAt() {
        return askedAt;
    }

    public @Nullable Instant getOrderedAt() {
        return orderedAt;
    }
}
