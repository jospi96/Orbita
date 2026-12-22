package it.orbita.marketplace.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.marketplace.model.SaleStatus;
import it.orbita.shared.entity.TenantScopedEntity;

/** Riga venduta su un marketplace: qui serve solo a scaricare la merce, l'ordine si gestisce sul canale. */
@Entity
@Table(name = "marketplace_sale")
public class MarketplaceSale extends TenantScopedEntity {

    private static final int MAX_PROBLEM = 300;

    @Column(name = "channel_id", nullable = false, updatable = false)
    private UUID channelId;

    @Column(name = "order_id", nullable = false, length = 100, updatable = false)
    private String orderId;

    @Column(name = "line_id", nullable = false, length = 100, updatable = false)
    private String lineId;

    @Column(nullable = false, length = 100, updatable = false)
    private String sku;

    @Column(name = "variant_id")
    private @Nullable UUID variantId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "ordered_at", nullable = false, updatable = false)
    private Instant orderedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SaleStatus status;

    /** Prenotazione di magazzino con cui e' uscita la merce: serve a farla rientrare. */
    @Column(name = "reservation_id")
    private @Nullable UUID reservationId;

    @Column(length = MAX_PROBLEM)
    private @Nullable String problem;

    protected MarketplaceSale() {}

    public MarketplaceSale(UUID channelId, String orderId, String lineId, String sku, int quantity, Instant orderedAt) {
        this.channelId = channelId;
        this.orderId = orderId;
        this.lineId = lineId;
        this.sku = sku;
        this.quantity = quantity;
        this.orderedAt = orderedAt;
    }

    public void applied(UUID variantId, UUID reservationId) {
        this.variantId = variantId;
        this.reservationId = reservationId;
        this.status = SaleStatus.APPLIED;
        this.problem = null;
    }

    public void problem(@Nullable UUID variantId, String problem) {
        this.variantId = variantId;
        this.status = SaleStatus.PROBLEM;
        this.problem = problem.length() > MAX_PROBLEM ? problem.substring(0, MAX_PROBLEM) : problem;
    }

    public void cancelled() {
        this.status = SaleStatus.CANCELLED;
        this.problem = null;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getLineId() {
        return lineId;
    }

    public String getSku() {
        return sku;
    }

    public @Nullable UUID getVariantId() {
        return variantId;
    }

    public int getQuantity() {
        return quantity;
    }

    public Instant getOrderedAt() {
        return orderedAt;
    }

    public SaleStatus getStatus() {
        return status;
    }

    public @Nullable UUID getReservationId() {
        return reservationId;
    }

    public @Nullable String getProblem() {
        return problem;
    }
}
