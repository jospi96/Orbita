package it.orbita.marketing.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.shared.entity.TenantScopedEntity;

/** Promemoria mandato per un carrello abbandonato e ordine che ne e' nato, se il cliente e' tornato. */
@Entity
@Table(name = "marketing_cart_reminder")
public class CartReminder extends TenantScopedEntity {

    @Column(name = "storefront_id", nullable = false, updatable = false)
    private UUID storefrontId;

    @Column(name = "cart_id", nullable = false, updatable = false)
    private UUID cartId;

    @Column(name = "cart_changed_at", nullable = false, updatable = false)
    private Instant cartChangedAt;

    @Column(nullable = false, updatable = false)
    private int step;

    @Column(nullable = false, length = 254, updatable = false)
    private String email;

    @Column(name = "cart_total", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal cartTotal;

    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    @Column(name = "order_id")
    private @Nullable UUID orderId;

    @Column(name = "order_number", length = 20)
    private @Nullable String orderNumber;

    /** Totale dell'ordine in euro. */
    @Column(name = "order_total", precision = 12, scale = 2)
    private @Nullable BigDecimal orderTotal;

    protected CartReminder() {}

    public CartReminder(Subject cart, int step, Instant now) {
        this.storefrontId = cart.storefrontId();
        this.cartId = cart.cartId();
        this.cartChangedAt = cart.changedAt();
        this.email = cart.email();
        this.cartTotal = cart.total();
        this.currency = cart.currency();
        this.step = step;
        this.sentAt = now;
    }

    /** Carrello a cui si riferisce il promemoria. */
    public record Subject(
            UUID cartId, UUID storefrontId, Instant changedAt, String email, BigDecimal total, String currency) {}

    public void recovered(UUID orderId, String orderNumber, BigDecimal total) {
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.orderTotal = total;
    }

    /** L'ordine nato dal promemoria e' stato annullato. */
    public void lost() {
        this.orderId = null;
        this.orderNumber = null;
        this.orderTotal = null;
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public UUID getCartId() {
        return cartId;
    }

    public Instant getCartChangedAt() {
        return cartChangedAt;
    }

    public int getStep() {
        return step;
    }

    public String getEmail() {
        return email;
    }

    public BigDecimal getCartTotal() {
        return cartTotal;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public @Nullable UUID getOrderId() {
        return orderId;
    }

    public @Nullable String getOrderNumber() {
        return orderNumber;
    }

    public @Nullable BigDecimal getOrderTotal() {
        return orderTotal;
    }
}
