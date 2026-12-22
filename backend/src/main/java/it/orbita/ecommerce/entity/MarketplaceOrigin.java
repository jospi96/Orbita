package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import org.jspecify.annotations.Nullable;

/**
 * Da quale marketplace arriva l'ordine e cosa si sa da li'. Incasso, spedizione e rimborsi si annotano
 * appena il canale li comunica: se mancano dei dati si applicano all'ordine quando e' completo.
 */
@Embeddable
public class MarketplaceOrigin {

    @Column(name = "marketplace_code", length = 60, updatable = false)
    private String code;

    @Column(name = "marketplace_name", length = 100, updatable = false)
    private String name;

    /** Numero dell'ordine sul marketplace. */
    @Column(name = "marketplace_order_id", length = 100, updatable = false)
    private String orderId;

    /** Falso se la merce parte dai magazzini del marketplace: quelli dell'azienda non si toccano. */
    @Column(name = "marketplace_own_stock", updatable = false)
    private boolean ownStock;

    @Column(name = "marketplace_paid_at")
    private @Nullable Instant paidAt;

    @Column(name = "marketplace_refunded", precision = 12, scale = 2)
    private BigDecimal refunded = BigDecimal.ZERO;

    @Column(name = "marketplace_shipped_at")
    private @Nullable Instant shippedAt;

    @Column(name = "marketplace_carrier", length = 100)
    private @Nullable String carrier;

    @Column(name = "marketplace_tracking", length = 100)
    private @Nullable String trackingNumber;

    protected MarketplaceOrigin() {}

    public MarketplaceOrigin(String code, String name, String orderId, boolean ownStock) {
        this.code = code;
        this.name = name;
        this.orderId = orderId;
        this.ownStock = ownStock;
    }

    public void paid(@Nullable Instant at) {
        if (paidAt == null) {
            this.paidAt = at;
        }
    }

    /** {@code total}: tutto quello che il marketplace ha reso finora, nella valuta dell'ordine. */
    public void refunded(BigDecimal total) {
        this.refunded = refunded.max(total);
    }

    public void shipped(Instant at, @Nullable String carrier, @Nullable String trackingNumber) {
        this.shippedAt = at;
        this.carrier = carrier;
        this.trackingNumber = trackingNumber;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getOrderId() {
        return orderId;
    }

    public boolean isOwnStock() {
        return ownStock;
    }

    public @Nullable Instant getPaidAt() {
        return paidAt;
    }

    public BigDecimal getRefunded() {
        return refunded;
    }

    public @Nullable Instant getShippedAt() {
        return shippedAt;
    }

    public @Nullable String getCarrier() {
        return carrier;
    }

    public @Nullable String getTrackingNumber() {
        return trackingNumber;
    }
}
