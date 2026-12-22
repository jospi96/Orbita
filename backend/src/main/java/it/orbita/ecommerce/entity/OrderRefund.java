package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Rimborso, anche parziale, nella valuta dell'ordine. Senza provider l'azienda lo fa a mano (es. bonifico). */
@Entity
@Table(name = "shop_refund")
public class OrderRefund extends TenantScopedEntity {

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "return_id", updatable = false)
    private @Nullable UUID returnId;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(length = 500)
    private @Nullable String reason;

    @Column(length = 60)
    private @Nullable String provider;

    @Column(name = "provider_reference", length = 100)
    private @Nullable String providerReference;

    @Column(name = "refunded_at", nullable = false, updatable = false)
    private Instant refundedAt;

    @ElementCollection
    @CollectionTable(name = "shop_refund_vat", joinColumns = @JoinColumn(name = "refund_id"))
    @OrderColumn(name = "position")
    private List<OrderVat> vat = new ArrayList<>();

    protected OrderRefund() {}

    public OrderRefund(
            UUID orderId, @Nullable UUID returnId, BigDecimal amount, @Nullable String reason, Instant refundedAt) {
        this.orderId = orderId;
        this.returnId = returnId;
        this.amount = amount;
        this.reason = reason;
        this.refundedAt = refundedAt;
    }

    public void splitVat(List<OrderVat> shares) {
        this.vat.clear();
        this.vat.addAll(shares);
    }

    public List<OrderVat> getVat() {
        return List.copyOf(vat);
    }

    public void madeBy(String provider, String providerReference) {
        this.provider = provider;
        this.providerReference = providerReference;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public @Nullable UUID getReturnId() {
        return returnId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public @Nullable String getReason() {
        return reason;
    }

    public @Nullable String getProvider() {
        return provider;
    }

    public @Nullable String getProviderReference() {
        return providerReference;
    }

    public Instant getRefundedAt() {
        return refundedAt;
    }
}
