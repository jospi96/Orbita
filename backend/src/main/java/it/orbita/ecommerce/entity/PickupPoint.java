package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.DomainValidationException;
import it.orbita.shared.util.Strings;

/**
 * Punto di ritiro: un magazzino dove il cliente passa a prendere l'ordine, con indirizzo, orari e
 * costo in euro (anche zero). La merce si preleva prima da quel magazzino.
 */
@Entity
@Table(name = "shop_pickup_point")
public class PickupPoint extends TenantScopedEntity {

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 300)
    private String address;

    @Column(name = "opening_hours", length = 500)
    private @Nullable String openingHours;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal fee;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean active = true;

    protected PickupPoint() {}

    public PickupPoint(
            UUID warehouseId,
            String name,
            String address,
            @Nullable String openingHours,
            BigDecimal fee,
            int position,
            boolean active) {
        update(warehouseId, name, address, openingHours, fee, position, active);
    }

    public void update(
            UUID warehouseId,
            String name,
            String address,
            @Nullable String openingHours,
            BigDecimal fee,
            int position,
            boolean active) {
        Objects.requireNonNull(fee, "fee");
        if (fee.signum() < 0) {
            throw new DomainValidationException("Il costo del ritiro non puo' essere negativo");
        }
        this.warehouseId = Objects.requireNonNull(warehouseId, "warehouseId");
        this.name = Strings.requireText(name, "Nome del punto di ritiro");
        this.address = Strings.requireText(address, "Indirizzo del punto di ritiro");
        this.openingHours = Strings.trimToNull(openingHours);
        this.fee = fee;
        this.position = position;
        this.active = active;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public @Nullable String getOpeningHours() {
        return openingHours;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public int getPosition() {
        return position;
    }

    public boolean isActive() {
        return active;
    }
}
