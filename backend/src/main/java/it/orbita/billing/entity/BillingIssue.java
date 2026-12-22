package it.orbita.billing.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Vendita o rimborso che non si e' potuto registrare da solo: qualcuno deve sistemare i dati e riprovare. */
@Entity
@Table(name = "billing_issue")
public class BillingIssue extends TenantScopedEntity {

    private static final int MAX_MESSAGE = 1000;

    @Column(name = "source_key", nullable = false, updatable = false, length = 60)
    private String sourceKey;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Column(name = "order_number", nullable = false, updatable = false, length = 20)
    private String orderNumber;

    @Column(name = "refund_id", updatable = false)
    private @Nullable UUID refundId;

    @Column(nullable = false, length = MAX_MESSAGE)
    private String message;

    protected BillingIssue() {}

    public BillingIssue(String sourceKey, UUID orderId, String orderNumber, @Nullable UUID refundId) {
        this.sourceKey = sourceKey;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.refundId = refundId;
    }

    public void describe(String newMessage) {
        this.message = newMessage.length() > MAX_MESSAGE ? newMessage.substring(0, MAX_MESSAGE) : newMessage;
    }

    public String getSourceKey() {
        return sourceKey;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public @Nullable UUID getRefundId() {
        return refundId;
    }

    public String getMessage() {
        return message;
    }
}
